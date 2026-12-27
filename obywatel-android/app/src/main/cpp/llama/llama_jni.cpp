// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
#include <jni.h>
#include "llama.h"
#include "qwen_budget.h"

#include <algorithm>
#include <atomic>
#include <climits>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <fcntl.h>
#include <limits>
#include <memory>
#include <mutex>
#include <stdexcept>
#include <string>
#include <sys/stat.h>
#include <unistd.h>
#include <unordered_map>
#include <utility>
#include <vector>

namespace {
constexpr int kMaxContext = 40960;
constexpr int kMaxThreads = 8;
constexpr int kMaxMessages = 64;
constexpr size_t kMaxInputBytes = 524288;
constexpr size_t kMaxTemplateBytes = 65536;
constexpr size_t kMaxPieceBytes = 16384;
constexpr int64_t kMaxModelBytes = 20LL * 1024 * 1024 * 1024;

struct Cancelled {};
struct PromptFull {};
struct PendingJavaException {};
struct FileCloser {
    void operator()(FILE * file) const noexcept { if (file) std::fclose(file); }
};

void acquireBackend();
void releaseBackend();

int qwenContext(const llama_model * model, int requested, llama_context_params & params, int keyBits, bool attempt) {
    char arch[32]{};
    const int length = llama_model_meta_val_str(model, "general.architecture", arch, sizeof arch);
    if (length <= 0 || length >= int(sizeof arch) || !qwen_budget::supported(arch)) return requested;
    auto dimension = [&](const char * suffix) {
        char text[32]{};
        const auto key = std::string(arch) + ".attention." + suffix;
        const int n = llama_model_meta_val_str(model, key.c_str(), text, sizeof text);
        if (n < 0) return 0; // Default to the embedding width per head.
        return n >= int(sizeof text) ? -1 : qwen_budget::dimension(text);
    };
    const auto unit = qwen_budget::cost(llama_model_n_layer(model), llama_model_n_head(model),
        llama_model_n_head_kv(model), llama_model_n_embd(model),
        dimension("key_length"), dimension("value_length"));
    uint64_t available = 0;
    const bool measured = qwen_budget::availableBytes(available);
    const int limit = attempt ? std::min(requested, static_cast<int>(llama_model_n_ctx_train(model))) :
        qwen_budget::selectContext(requested, llama_model_n_ctx_train(model),
                                                 unit, measured, available);
    if (limit < 128) throw std::bad_alloc();
    // Budget at FP16 even when using smaller keys. Quantized V would require Flash Attention.
    params.type_v = GGML_TYPE_F16;
    params.type_k = keyBits == 8 ? GGML_TYPE_Q8_0 : keyBits == 4 ? GGML_TYPE_Q4_0 : GGML_TYPE_F16;
    return limit;
}

struct Session {
    Session(int context, int workers) : requestedTokens(context), contextTokens(context), threads(workers) { acquireBackend(); }
    bool vocabularyOnly = false;
    bool useMap = true;
    int keyBits = 16;
    int pagedBatch = 0;
    bool tryAllocation = false;
    int gpuLayers = 0;
    bool distill = false;
    bool forceChatML = false;
    bool adaptiveOutput = false;
    int qwenMode = 0; // 0: model template, 1: direct, 2: bounded reasoning
    llama_token endThought = LLAMA_TOKEN_NULL;
    bool inThought = false;
    ggml_backend_dev_t devices[2]{};
    std::vector<llama_token> ids;
    const int requestedTokens;
    int contextTokens;
    const int threads;
    std::mutex operation;
    std::atomic<bool> cancelled{false};
    std::atomic<bool> closed{false};
    llama_model * model = nullptr;
    llama_context * context = nullptr;
    llama_batch_ext * batch = nullptr;
    llama_sampler * sampler = nullptr;
    std::unique_ptr<FILE, FileCloser> modelFile;
    int inputTokens = 0;
    int outputTokens = 0;
    int maxOutputTokens = 0;
    bool prepared = false;
    bool finished = false;

    void clearRequest() {
        inThought = false;
        endThought = LLAMA_TOKEN_NULL;
        prepared = false;
        finished = false;
        inputTokens = 0;
        outputTokens = 0;
        maxOutputTokens = 0;
        if (batch) { llama_batch_ext_free(batch); batch = nullptr; }
        if (sampler) { llama_sampler_free(sampler); sampler = nullptr; }
        if (context) llama_memory_clear(llama_get_memory(context), false);
    }

    ~Session() {
        if (batch) llama_batch_ext_free(batch);
        if (sampler) llama_sampler_free(sampler);
        if (context) llama_free(context);
        if (model) llama_model_free(model);
        modelFile.reset();
        releaseBackend();
    }
};

std::mutex backendMutex;
size_t backendUsers = 0;
std::mutex handlesMutex;
std::unordered_map<jlong, std::shared_ptr<Session>> handles;
jlong nextHandle = 1;

void checkCancelled(const Session & session) {
    if (session.cancelled.load(std::memory_order_acquire) ||
        session.closed.load(std::memory_order_acquire)) throw Cancelled{};
}

bool abortRequested(void * data) {
    auto * session = static_cast<Session *>(data);
    return session->cancelled.load(std::memory_order_acquire) ||
           session->closed.load(std::memory_order_acquire);
}

bool continueLoading(float, void * data) { return !abortRequested(data); }

void acquireBackend() {
    std::lock_guard<std::mutex> guard(backendMutex);
    if (backendUsers == 0) {
        // Upstream diagnostics can contain paths and model text. Keep them out of logcat.
        llama_log_set([](ggml_log_level, const char *, void *) {}, nullptr);
        ggml_log_set([](ggml_log_level, const char *, void *) {}, nullptr);
        llama_backend_init();
    }
    ++backendUsers;
}

void releaseBackend() {
    std::lock_guard<std::mutex> guard(backendMutex);
    if (--backendUsers == 0) llama_backend_free();
}

std::shared_ptr<Session> getSession(jlong handle) {
    std::lock_guard<std::mutex> guard(handlesMutex);
    const auto found = handles.find(handle);
    if (found == handles.end()) throw std::runtime_error("Invalid runtime handle");
    return found->second;
}

void throwJava(JNIEnv * env, const char * type, const char * message) {
    if (env->ExceptionCheck()) return;
    jclass exceptionClass = env->FindClass(type);
    if (exceptionClass) {
        env->ThrowNew(exceptionClass, message);
        env->DeleteLocalRef(exceptionClass);
    }
}

template<typename Result, typename Function>
Result translated(JNIEnv * env, Result fallback, Function action) {
    try { return action(); }
    catch (const PendingJavaException &) { /* The JVM already owns the exception. */ }
    catch (const PromptFull &) {
        throwJava(env, "java/lang/IllegalArgumentException", "GGUF_CONTEXT_FULL");
    }
    catch (const Cancelled &) {
        throwJava(env, "java/util/concurrent/CancellationException", "Local generation cancelled");
    } catch (const std::bad_alloc &) {
        throwJava(env, "java/lang/OutOfMemoryError", "Local runtime allocation failed");
    } catch (const std::invalid_argument &) {
        throwJava(env, "java/lang/IllegalArgumentException", "Invalid local inference request");
    } catch (...) {
        throwJava(env, "java/lang/IllegalStateException", "Local inference runtime failed");
    }
    return fallback;
}

struct LocalRef {
    JNIEnv * env;
    jobject value;
    ~LocalRef() { if (value) env->DeleteLocalRef(value); }
};

bool validUtf8(const std::string & value) {
    size_t i = 0;
    while (i < value.size()) {
        const auto first = static_cast<unsigned char>(value[i++]);
        if (first < 0x80) continue;
        uint32_t code;
        int extra;
        uint32_t minimum;
        if (first >= 0xc2 && first <= 0xdf) { code = first & 0x1f; extra = 1; minimum = 0x80; }
        else if (first >= 0xe0 && first <= 0xef) { code = first & 0x0f; extra = 2; minimum = 0x800; }
        else if (first >= 0xf0 && first <= 0xf4) { code = first & 0x07; extra = 3; minimum = 0x10000; }
        else return false;
        if (static_cast<size_t>(extra) > value.size() - i) return false;
        for (int j = 0; j < extra; ++j) {
            const auto part = static_cast<unsigned char>(value[i++]);
            if ((part & 0xc0) != 0x80) return false;
            code = (code << 6) | (part & 0x3f);
        }
        if (code < minimum || code > 0x10ffff || (code >= 0xd800 && code <= 0xdfff)) return false;
    }
    return true;
}

std::string bytes(JNIEnv * env, jbyteArray value, size_t maximum) {
    if (!value) throw std::invalid_argument("Missing bytes");
    const jsize size = env->GetArrayLength(value);
    if (size <= 0 || static_cast<size_t>(size) > maximum) throw std::invalid_argument("Invalid byte count");
    std::string result(static_cast<size_t>(size), '\0');
    env->GetByteArrayRegion(value, 0, size, reinterpret_cast<jbyte *>(result.data()));
    if (env->ExceptionCheck()) throw PendingJavaException{};
    if (result.find('\0') != std::string::npos || !validUtf8(result)) throw std::invalid_argument("Invalid text encoding");
    return result;
}

std::string role(JNIEnv * env, jstring value) {
    if (!value) throw std::invalid_argument("Missing role");
    const jsize size = env->GetStringLength(value);
    if (size < 1 || size > 16) throw std::invalid_argument("Invalid role");
    jchar chars[16];
    env->GetStringRegion(value, 0, size, chars);
    if (env->ExceptionCheck()) throw PendingJavaException{};
    std::string result;
    for (jsize i = 0; i < size; ++i) {
        if (chars[i] > 127) throw std::invalid_argument("Invalid role");
        result.push_back(static_cast<char>(chars[i]));
    }
    if (result != "system" && result != "user" && result != "assistant") throw std::invalid_argument("Unsupported role");
    return result;
}

std::vector<llama_token> tokenize(const llama_vocab * vocab, const std::string & text,
                                  bool addSpecial, int maximum) {
    const int needed = llama_tokenize(vocab, text.data(), static_cast<int32_t>(text.size()),
                                      nullptr, 0, addSpecial, true);
    if (needed != INT32_MIN && -static_cast<int64_t>(needed) > maximum) throw PromptFull{};
    if (needed == INT32_MIN || needed > 0)
        throw std::invalid_argument("Context limit exceeded");
    std::vector<llama_token> result(static_cast<size_t>(-needed));
    if (result.empty()) return result;
    const int written = llama_tokenize(vocab, text.data(), static_cast<int32_t>(text.size()),
                                       result.data(), static_cast<int32_t>(result.size()), addSpecial, true);
    if (written < 0 || written > static_cast<int>(result.size())) throw std::runtime_error("Tokenization failed");
    result.resize(static_cast<size_t>(written));
    return result;
}

void rejectControlTokens(const llama_vocab * vocab, const std::string & text, int maximum) {
    for (const auto token : tokenize(vocab, text, false, maximum)) {
        const auto flags = llama_vocab_get_attr(vocab, token);
        if ((flags & (LLAMA_TOKEN_ATTR_CONTROL | LLAMA_TOKEN_ATTR_USER_DEFINED)) != 0)
            throw std::invalid_argument("Control token in message content");
    }
}

void decode(Session & session, const llama_token * tokens, int count, int start) {
    const int batchLimit = static_cast<int>(llama_n_batch(session.context));
    for (int offset = 0; offset < count;) {
        checkCancelled(session);
        const int length = std::min(batchLimit, count - offset);
        llama_batch_ext_clear(session.batch);
        for (int i = 0; i < length; ++i) {
            const auto index = llama_batch_ext_add_token(session.batch, 0, tokens[offset + i]);
            const llama_pos position = start + offset + i;
            if (index < 0 || !llama_batch_ext_set_pos(session.batch, index, &position))
                throw std::runtime_error("Batch creation failed");
            if (offset + i == count - 1 && !llama_batch_ext_set_output_logits(session.batch, index, true))
                throw std::runtime_error("Batch output failed");
        }
        const int result = llama_process(session.context, LLAMA_PROCESS_TYPE_DECODE, session.batch);
        checkCancelled(session);
        if (result == 2) throw Cancelled{};
        if (result != 0) throw std::runtime_error("Model evaluation failed");
        offset += length;
    }
}
} // namespace

extern "C" JNIEXPORT jlong JNICALL
Java_pl_gov_obywatel_android_ai_assistant_data_LlamaJniBridge_create(JNIEnv * env, jobject, jint contextTokens, jint threads) {
    return translated<jlong>(env, 0, [&] {
        if (contextTokens < 128 || contextTokens > kMaxContext || threads < 1 || threads > kMaxThreads)
            throw std::invalid_argument("Invalid runtime limits");
        auto session = std::make_shared<Session>(contextTokens, threads);
        std::lock_guard<std::mutex> guard(handlesMutex);
        if (nextHandle == std::numeric_limits<jlong>::max()) throw std::runtime_error("Runtime handle limit reached");
        const auto handle = nextHandle++;
        handles.emplace(handle, std::move(session));
        return handle;
    });
}

extern "C" JNIEXPORT void JNICALL
Java_pl_gov_obywatel_android_ai_assistant_data_LlamaJniBridge_load(JNIEnv * env, jobject, jlong handle, jbyteArray path) {
    translated<int>(env, 0, [&] {
        const auto session = getSession(handle);
        std::lock_guard<std::mutex> guard(session->operation);
        checkCancelled(*session);
        if (session->model) throw std::runtime_error("Model already loaded");
        const auto filename = bytes(env, path, 4096);
        if (filename[0] != '/') throw std::invalid_argument("Model path must be absolute");
        const int fd = open(filename.c_str(), O_RDONLY | O_CLOEXEC | O_NOFOLLOW);
        if (fd < 0) throw std::runtime_error("Model unavailable");
        struct stat info{};
        if (fstat(fd, &info) != 0 || !S_ISREG(info.st_mode) || info.st_size <= 0 || info.st_size > kMaxModelBytes) {
            ::close(fd);
            throw std::runtime_error("Invalid model file");
        }
        FILE * opened = fdopen(fd, "rb");
        if (!opened) { ::close(fd); throw std::runtime_error("Model unavailable"); }
        session->modelFile.reset(opened);
        auto parameters = llama_model_default_params();
        parameters.vocab_only = session->vocabularyOnly;
        parameters.devices = session->devices;
        parameters.n_gpu_layers = 0;
#ifdef OBYWATEL_VULKAN
        if (session->gpuLayers > 0) {
            for (size_t i = 0; i < ggml_backend_dev_count(); ++i) {
                auto dev = ggml_backend_dev_get(i);
                if (std::strncmp(ggml_backend_dev_name(dev), "Vulkan", 6) != 0) continue;
                session->devices[0] = dev;
                parameters.n_gpu_layers = session->gpuLayers;
                break;
            }
            if (!session->devices[0]) throw std::runtime_error("Vulkan unavailable");
        }
#endif
        parameters.load_mode = session->useMap ? LLAMA_LOAD_MODE_MMAP : LLAMA_LOAD_MODE_NONE;
        // MMAP without MLOCK lets Android reclaim clean weight pages.
        if (session->pagedBatch) parameters.use_extra_bufts = false;
        parameters.progress_callback = continueLoading;
        parameters.progress_callback_user_data = session.get();
        session->model = llama_model_load_from_file_ptr(session->modelFile.get(), parameters);
        checkCancelled(*session);
        if (!session->model) throw std::runtime_error("Model loading failed");
        if (session->vocabularyOnly) return 0;
        if (llama_model_has_encoder(session->model) || !llama_model_has_decoder(session->model))
            throw std::invalid_argument("Unsupported model architecture");
        auto contextParameters = llama_context_default_params();
        session->contextTokens = qwenContext(session->model, session->contextTokens, contextParameters, session->keyBits, session->tryAllocation);
        checkCancelled(*session);
        contextParameters.n_ctx = session->contextTokens;
        contextParameters.n_batch = std::min(session->contextTokens, 256);
        contextParameters.n_ubatch = contextParameters.n_batch;
        if (session->pagedBatch) {
            contextParameters.n_batch = std::min(session->contextTokens, session->pagedBatch);
            contextParameters.n_ubatch = std::min(contextParameters.n_batch,
                static_cast<uint32_t>(session->pagedBatch / 2));
            if (contextParameters.type_k == GGML_TYPE_Q8_0 || contextParameters.type_k == GGML_TYPE_Q4_0) {
                contextParameters.flash_attn_type = LLAMA_FLASH_ATTN_TYPE_AUTO;
                contextParameters.type_v = contextParameters.type_k;
            }
        }
        contextParameters.n_threads = session->threads;
        contextParameters.n_threads_batch = session->threads;
        contextParameters.offload_kqv = session->gpuLayers > 0;
        contextParameters.op_offload = false;
        contextParameters.abort_callback = abortRequested;
        contextParameters.abort_callback_data = session.get();
        session->context = llama_init_from_model(session->model, contextParameters);
        checkCancelled(*session);
        // Retry only failed context allocations, never a partially generated reply.
        while (!session->context && session->pagedBatch && session->contextTokens > 512) {
            session->contextTokens = std::max(session->contextTokens / 2, 512);
            contextParameters.n_ctx = session->contextTokens;
            contextParameters.n_batch = 64;
            contextParameters.n_ubatch = 32;
            session->context = llama_init_from_model(session->model, contextParameters);
            checkCancelled(*session);
        }
        if (!session->context && session->pagedBatch && contextParameters.type_v != GGML_TYPE_F16) {
            // Fall back without re-reading the weights on backends lacking quantized V.
            contextParameters.type_v = GGML_TYPE_F16;
            contextParameters.n_batch = 64;
            contextParameters.n_ubatch = 32;
            session->context = llama_init_from_model(session->model, contextParameters);
            checkCancelled(*session);
        }
        if (!session->context) throw std::runtime_error("Context creation failed");
        return 0;
    });
}

extern "C" JNIEXPORT jint JNICALL
Java_pl_gov_obywatel_android_ai_assistant_data_LlamaJniBridge_activeContext(
        JNIEnv * env, jobject, jlong handle, jint requested) {
    return translated<jint>(env, 0, [&] {
        const auto session = getSession(handle);
        std::lock_guard<std::mutex> guard(session->operation);
        checkCancelled(*session);
        if (!session->context || session->requestedTokens != requested)
            throw std::invalid_argument("Invalid context query");
        return session->contextTokens;
    });
}

extern "C" JNIEXPORT jint JNICALL
Java_pl_gov_obywatel_android_ai_assistant_data_LlamaJniBridge_prepare(
        JNIEnv * env, jobject, jlong handle, jobjectArray roles, jobjectArray contents,
        jint maxOutputTokens, jfloat temperature, jfloat topP) {
    return translated<jint>(env, 0, [&] {
        const auto session = getSession(handle);
        std::lock_guard<std::mutex> guard(session->operation);
        checkCancelled(*session);
        if (!session->model || (!session->context && !session->vocabularyOnly)) throw std::runtime_error("Model not loaded");
        // A rejected new request must never leave the previous turn generatable.
        session->clearRequest();
        if (!roles || !contents || maxOutputTokens < 1 || maxOutputTokens > kMaxContext ||
            !std::isfinite(temperature) || temperature < 0.0f || temperature > 2.0f ||
            !std::isfinite(topP) || topP <= 0.0f || topP > 1.0f)
            throw std::invalid_argument("Invalid generation parameters");
        const jsize count = env->GetArrayLength(roles);
        if (count < 1 || count > kMaxMessages || env->GetArrayLength(contents) != count)
            throw std::invalid_argument("Invalid messages");
        std::vector<std::string> roleNames;
        std::vector<std::string> texts;
        roleNames.reserve(count);
        texts.reserve(count);
        size_t totalBytes = 0;
        bool hasUser = false;
        const auto * vocab = llama_model_get_vocab(session->model);
        for (jsize i = 0; i < count; ++i) {
            checkCancelled(*session);
            LocalRef roleValue{env, env->GetObjectArrayElement(roles, i)};
            LocalRef contentValue{env, env->GetObjectArrayElement(contents, i)};
            if (env->ExceptionCheck()) throw PendingJavaException{};
            roleNames.push_back(role(env, static_cast<jstring>(roleValue.value)));
            texts.push_back(bytes(env, static_cast<jbyteArray>(contentValue.value), kMaxInputBytes - totalBytes));
            totalBytes += texts.back().size();
            hasUser = hasUser || roleNames.back() == "user";
            rejectControlTokens(vocab, texts.back(), session->requestedTokens);
        }
        if (!hasUser) throw std::invalid_argument("A user message is required");
        // Only use the ChatML prefix if the model has both dedicated delimiters.
        bool qwen = false;
        if (session->qwenMode) {
            const auto open = tokenize(vocab, "<think>", false, 32);
            const auto close = tokenize(vocab, "</think>", false, 32);
            qwen = open.size() == 1 && close.size() == 1 && open.front() != close.front();
            if (qwen) {
                session->endThought = close.front();
                session->inThought = qwen_budget::thoughtBudget(session->qwenMode, maxOutputTokens) > 0;
            }
        }
        const char * chatTemplate = qwen ? "chatml" : llama_model_chat_template(session->model, nullptr);
        if (session->distill && (session->forceChatML || !chatTemplate || !*chatTemplate)) chatTemplate = "chatml";
        if (!chatTemplate || !*chatTemplate || strnlen(chatTemplate, kMaxTemplateBytes + 1) > kMaxTemplateBytes)
            throw std::invalid_argument("Model template unavailable");
        std::vector<llama_chat_message> messages;
        messages.reserve(count);
        for (jsize i = 0; i < count; ++i) messages.push_back({roleNames[i].c_str(), texts[i].c_str()});
        int needed = llama_chat_apply_template(chatTemplate, messages.data(), messages.size(), true, nullptr, 0);
        if (needed <= 0 && session->distill) {
            chatTemplate = "chatml";
            needed = llama_chat_apply_template(chatTemplate, messages.data(), messages.size(), true, nullptr, 0);
        }
        if (needed <= 0 || static_cast<size_t>(needed) > kMaxInputBytes + kMaxTemplateBytes)
            throw std::invalid_argument("Unsupported model template");
        std::string formatted(static_cast<size_t>(needed), '\0');
        const int written = llama_chat_apply_template(chatTemplate, messages.data(), messages.size(), true,
                                                       formatted.data(), static_cast<int32_t>(formatted.size()));
        if (written != needed) throw std::runtime_error("Template formatting failed");
        if (qwen) formatted += session->inThought ? "<think>\n" : "<think>\n\n</think>\n\n";
        const auto tokens = tokenize(vocab, formatted, true, session->requestedTokens);
        if (session->pagedBatch && session->adaptiveOutput &&
                tokens.size() + static_cast<size_t>(std::min(96, int(maxOutputTokens))) > size_t(session->contextTokens))
            throw PromptFull{};
        if (session->adaptiveOutput) {
            maxOutputTokens = qwen_budget::remainingOutput(tokens.size(), maxOutputTokens, session->contextTokens);
            if (maxOutputTokens < 32 && session->inThought)
                throw std::invalid_argument("Insufficient context for reasoning");
        }
        if (!qwen_budget::fits(tokens.size(), maxOutputTokens, session->requestedTokens))
            throw std::invalid_argument("Context limit exceeded");
        if (!qwen_budget::fits(tokens.size(), maxOutputTokens, session->contextTokens))
            throw std::bad_alloc();
        if (session->vocabularyOnly) {
            session->ids = tokens;
            return static_cast<jint>(tokens.size());
        }
        session->batch = llama_batch_ext_init(session->context);
        session->sampler = llama_sampler_chain_init(llama_sampler_chain_default_params());
        if (!session->batch || !session->sampler) throw std::runtime_error("Generation setup failed");
        if (qwen && maxOutputTokens >= 32) {
            temperature = session->inThought ? 0.6f : 0.7f;
            topP = session->inThought ? 0.95f : 0.8f;
            llama_sampler_chain_add(session->sampler, llama_sampler_init_top_k(20));
        }
        if (temperature == 0.0f) {
            llama_sampler_chain_add(session->sampler, llama_sampler_init_greedy());
        } else {
            llama_sampler_chain_add(session->sampler, llama_sampler_init_top_p(topP, 1));
            llama_sampler_chain_add(session->sampler, llama_sampler_init_temp(temperature));
            llama_sampler_chain_add(session->sampler, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
        }
        decode(*session, tokens.data(), static_cast<int>(tokens.size()), 0);
        session->inputTokens = static_cast<int>(tokens.size());
        session->maxOutputTokens = maxOutputTokens;
        session->prepared = true;
        checkCancelled(*session);
        return static_cast<jint>(session->inputTokens);
    });
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_pl_gov_obywatel_android_ai_assistant_data_LlamaJniBridge_next(JNIEnv * env, jobject, jlong handle) {
    return translated<jbyteArray>(env, nullptr, [&]() -> jbyteArray {
        const auto session = getSession(handle);
        std::lock_guard<std::mutex> guard(session->operation);
        checkCancelled(*session);
        if (!session->prepared) throw std::runtime_error("Generation not prepared");
        if (session->finished || session->outputTokens >= session->maxOutputTokens) return nullptr;
        const auto * vocab = llama_model_get_vocab(session->model);
        const bool hidden = session->inThought;
        const bool reserveAnswer = hidden && session->outputTokens + 1 >= qwen_budget::thoughtBudget(session->qwenMode, session->maxOutputTokens);
        auto token = reserveAnswer ? session->endThought : llama_sampler_sample(session->sampler, session->context, -1);
        if (hidden && llama_vocab_is_eog(vocab, token)) token = session->endThought;
        if (hidden && token == session->endThought) session->inThought = false;
        if (llama_vocab_is_eog(vocab, token)) { session->finished = true; return nullptr; }
        char small[256];
        int length = llama_token_to_piece(vocab, token, small, sizeof(small), 0, false);
        std::vector<char> larger;
        const char * data = small;
        if (length < 0) {
            if (length == INT32_MIN || -static_cast<int64_t>(length) > static_cast<int64_t>(kMaxPieceBytes))
                throw std::runtime_error("Token piece limit exceeded");
            larger.resize(static_cast<size_t>(-length));
            length = llama_token_to_piece(vocab, token, larger.data(), static_cast<int32_t>(larger.size()), 0, false);
            if (length < 0 || static_cast<size_t>(length) > larger.size()) throw std::runtime_error("Token conversion failed");
            data = larger.data();
        }
        decode(*session, &token, 1, session->inputTokens + session->outputTokens);
        ++session->outputTokens;
        checkCancelled(*session);
        if (hidden) return env->NewByteArray(0);
        jbyteArray result = env->NewByteArray(length);
        if (!result) throw PendingJavaException{};
        if (length) env->SetByteArrayRegion(result, 0, length, reinterpret_cast<const jbyte *>(data));
        if (env->ExceptionCheck()) { env->DeleteLocalRef(result); throw PendingJavaException{}; }
        return result;
    });
}

extern "C" JNIEXPORT void JNICALL
Java_pl_gov_obywatel_android_ai_assistant_data_LlamaJniBridge_cancel(JNIEnv * env, jobject, jlong handle) {
    translated<int>(env, 0, [&] {
        std::lock_guard<std::mutex> guard(handlesMutex);
        const auto found = handles.find(handle);
        if (found != handles.end()) found->second->cancelled.store(true, std::memory_order_release);
        return 0;
    });
}

extern "C" JNIEXPORT void JNICALL
Java_pl_gov_obywatel_android_ai_assistant_data_LlamaJniBridge_close(JNIEnv * env, jobject, jlong handle) {
    translated<int>(env, 0, [&] {
        std::shared_ptr<Session> removed;
        {
            std::lock_guard<std::mutex> guard(handlesMutex);
            const auto found = handles.find(handle);
            if (found == handles.end()) return 0;
            removed = std::move(found->second);
            handles.erase(found);
            removed->closed.store(true, std::memory_order_release);
            removed->cancelled.store(true, std::memory_order_release);
        }
        // In-flight JNI calls retain shared ownership until their abort/cleanup ends.
        // Do not wait on operation here: cancel/close must interrupt a running decode.
        return 0;
    });
}

extern "C" JNIEXPORT jboolean JNICALL
Java_pl_gov_obywatel_android_ai_assistant_data_LlamaJniBridge_vulkanBuilt(JNIEnv *, jobject) {
#ifdef OBYWATEL_VULKAN
    return JNI_TRUE;
#else
    return JNI_FALSE;
#endif
}

extern "C" JNIEXPORT void JNICALL
Java_pl_gov_obywatel_android_ai_assistant_data_LlamaJniBridge_configureMemory(
        JNIEnv * env, jobject, jlong handle, jboolean map, jint bits, jint layers, jboolean distill, jboolean chatML, jint qwenMode, jboolean adaptiveOutput) {
    translated<int>(env, 0, [&] {
        const auto session = getSession(handle);
        std::lock_guard<std::mutex> guard(session->operation);
        if (session->model || (bits != 16 && bits != 8 && bits != 4))
            throw std::invalid_argument("Invalid memory configuration");
        if (layers < 0 || layers > 8) throw std::invalid_argument("Invalid GPU layer count");
#ifndef OBYWATEL_VULKAN
        if (layers) throw std::runtime_error("Vulkan disabled");
#endif
        session->gpuLayers = layers;
        session->distill = distill == JNI_TRUE;
        if (qwenMode < 0 || qwenMode > 2) throw std::invalid_argument("Invalid Qwen mode");
        session->adaptiveOutput = adaptiveOutput == JNI_TRUE;
        session->qwenMode = qwenMode;
        session->forceChatML = chatML == JNI_TRUE;
        session->useMap = map == JNI_TRUE;
        session->keyBits = bits;
        return 0;
    });
}

extern "C" JNIEXPORT void JNICALL
Java_pl_gov_obywatel_android_ai_assistant_data_LlamaJniBridge_vocabularyOnly(JNIEnv * env, jobject, jlong handle) {
    translated<int>(env, 0, [&] {
        const auto session = getSession(handle);
        std::lock_guard<std::mutex> guard(session->operation);
        if (session->model) throw std::runtime_error("Model already loaded");
        session->vocabularyOnly = true;
        return 0;
    });
}

extern "C" JNIEXPORT jintArray JNICALL
Java_pl_gov_obywatel_android_ai_assistant_data_LlamaJniBridge_inputIds(JNIEnv * env, jobject, jlong handle) {
    return translated<jintArray>(env, nullptr, [&] {
        const auto session = getSession(handle);
        std::lock_guard<std::mutex> guard(session->operation);
        checkCancelled(*session);
        if (session->ids.empty()) throw std::runtime_error("Missing prompt");
        const auto n = static_cast<jsize>(session->ids.size());
        auto result = env->NewIntArray(n);
        if (!result) throw PendingJavaException{};
        env->SetIntArrayRegion(result, 0, n, session->ids.data());
        session->ids.clear();
        return result;
    });
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_pl_gov_obywatel_android_ai_assistant_data_LlamaJniBridge_piece(JNIEnv * env, jobject, jlong handle, jint token) {
    return translated<jbyteArray>(env, nullptr, [&]() -> jbyteArray {
        const auto session = getSession(handle);
        std::lock_guard<std::mutex> guard(session->operation);
        checkCancelled(*session);
        if (!session->model || !session->vocabularyOnly) throw std::runtime_error("Missing vocabulary");
        const auto vocab = llama_model_get_vocab(session->model);
        if (token < 0 || token >= llama_vocab_n_tokens(vocab)) throw std::invalid_argument("Invalid token");
        if (llama_vocab_is_eog(vocab, token)) return nullptr;
        char data[4096];
        int n = llama_token_to_piece(vocab, token, data, sizeof(data), 0, false);
        if (n < 0) throw std::invalid_argument("Invalid piece");
        auto result = env->NewByteArray(n);
        if (!result) throw PendingJavaException{};
        if (n) env->SetByteArrayRegion(result, 0, n, reinterpret_cast<const jbyte *>(data));
        return result;
    });
}

extern "C" JNIEXPORT void JNICALL
Java_pl_gov_obywatel_android_ai_assistant_data_LlamaJniBridge_configurePaging(
        JNIEnv * env, jobject, jlong handle, jint batch, jboolean attempt) {
    translated<int>(env, 0, [&] {
        const auto session = getSession(handle);
        std::lock_guard<std::mutex> guard(session->operation);
        if (session->model || !session->useMap || session->gpuLayers ||
                (batch != 64 && batch != 128 && batch != 256))
            throw std::invalid_argument("Invalid paging profile");
        session->pagedBatch = batch;
        session->tryAllocation = attempt == JNI_TRUE;
        return 0;
    });
}
