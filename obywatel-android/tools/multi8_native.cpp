// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
// Reference decoder for the pinned, trusted Multi8 GGUF only.
#include <ggml.h>
#ifdef MULTI8_VK
#include <ggml-vulkan.h>
#include <ggml-alloc.h>
#include <ggml-backend.h>
#endif
#include <gguf.h>
#include <memory>
#include <algorithm>
#ifndef MULTI8_JNI
#include <cblas.h>
#endif
#include <nlohmann/json.hpp>
#include <fstream>
#include <vector>
#include <map>
#include <cmath>
#include <iostream>
using namespace std;
using J=nlohmann::json;
static void check(bool ok){if(!ok) throw runtime_error("invalid Multi8 graph");}
struct Signal {
    int c=0,t=0;
    vector<float> x;
    Signal()=default;
    Signal(int channels,int length):c(channels),t(length) {
        check(c>0 && c<=2048 && t>0 && t<=2067200);
        x.resize(size_t(c)*t);
    }
};
// A[M,K] (or its transpose) times B[K,N]. Reference path prioritizes parity.
#ifdef MULTI8_VK
struct Weight {
    ggml_context *ctx=nullptr;
    ggml_tensor *tensor=nullptr;
    ggml_backend_buffer_t buffer=nullptr;
    ~Weight(){ if(buffer) ggml_backend_buffer_free(buffer); if(ctx) ggml_free(ctx); }
};
using Weights=map<const float*,unique_ptr<Weight>>;
static thread_local Weights *resident=nullptr;
#endif
static thread_local bool multi8Cpu = false;
static void product(bool trans,int m,int n,int k,const float *a,const float *b,float *dst,const float *key=nullptr){
    if(multi8Cpu){
        for(int i=0;i<m;i++) for(int q=0;q<k;q++){
            float coeff=trans?a[q*m+i]:a[i*k+q];
            const float *row=b+q*n;
            float *out=dst+i*n;
            for(int j=0;j<n;j++) out[j]+=coeff*row[j];
        }
        return;
    }
    if(!key) key=a;
#ifdef MULTI8_VK
    // Avoid large N dispatches on Mesa and bound the intermediate Vulkan buffers.
    // Cap each mobile input/output tile at about 4 MiB per tensor.
    const int tile = max(1,min(1024,(1024*1024)/max(1,max(k,m))));
    if(n>tile){
        for(int start=0;start<n;start+=tile){
            int width=min(tile,n-start);
            vector<float> part(k*width), result(m*width);
            for(int j=0;j<k;j++)
                copy_n(b+j*n+start,width,part.data()+j*width);
            product(trans,m,width,k,a,part.data(),result.data(),key);
            for(int i=0;i<m;i++) for(int j=0;j<width;j++)
                dst[i*n+start+j]+=result[i*width+j];
        }
        return;
    }
    // Align final channel blocks and reduction tails without padding audio.
    if(m<64 || k%64){
        int rows=max(64,m), inner=(k+63)/64*64;
        vector<float> lhs(rows*inner), rhs(inner*n), result(rows*n);
        for(int i=0;i<m;i++) for(int j=0;j<k;j++)
            lhs[i*inner+j]=trans?a[j*m+i]:a[i*k+j];
        copy_n(b,k*n,rhs.data());
        product(false,rows,n,inner,lhs.data(),rhs.data(),result.data(),key);
        for(int i=0;i<m*n;i++) dst[i]+=result[i];
        return;
    }
    check(ggml_backend_vk_get_device_count()>0);
    static auto vk=ggml_backend_vk_init(0);
    check(vk);
    auto *ctx=ggml_init({2*1024*1024,nullptr,true});
    check(ctx);
    unique_ptr<ggml_context,decltype(&ggml_free)> scratch(ctx,ggml_free);
    Weight local;
    Weight *slot=&local;
    if(resident){
        auto &item=(*resident)[key];
        if(!item) item=make_unique<Weight>();
        slot=item.get();
    }
    bool upload=!slot->tensor;
    if(upload){
        slot->ctx=ggml_init({16384,nullptr,true});
        check(slot->ctx);
        slot->tensor=ggml_new_tensor_2d(slot->ctx,GGML_TYPE_F32,k,m);
        slot->buffer=ggml_backend_alloc_ctx_tensors(slot->ctx,vk);
        check(slot->buffer);
    }
    auto *left=slot->tensor;
    check(left->ne[0]==k && left->ne[1]==m);
    auto *right=ggml_new_tensor_2d(ctx,GGML_TYPE_F32,k,n);
    auto *result=ggml_mul_mat(ctx,left,right);
#if defined(MULTI8_JNI) || defined(MULTI8_FRONT)
    check(ggml_prec_set_acc(result,GGML_PREC_F32));
#else
    ggml_mul_mat_set_prec(result,GGML_PREC_F32);
#endif
    check(ggml_backend_supports_op(vk,result));
    auto *graph=ggml_new_graph(ctx);
    ggml_build_forward_expand(graph,result);
    auto buf=ggml_backend_alloc_ctx_tensors(ctx,vk);
    check(buf);
    vector<float> tmp(max({k*m,k*n,m*n}));
    if(trans){
        for(int i=0;i<m;i++) for(int j=0;j<k;j++) tmp[i*k+j]=a[j*m+i];
        a=tmp.data();
    }
#ifdef CHECK_PRODUCTS
    vector<float> reference(m*n);
    cblas_sgemm(CblasRowMajor,CblasNoTrans,CblasNoTrans,m,n,k,1,a,k,b,n,0,reference.data(),n);
#endif
    if(upload) ggml_backend_tensor_set(left,a,0,ggml_nbytes(left));
    for(int i=0;i<n;i++) for(int j=0;j<k;j++) tmp[i*k+j]=b[j*n+i];
    ggml_backend_tensor_set(right,tmp.data(),0,ggml_nbytes(right));
    check(ggml_backend_graph_compute(vk,graph)==GGML_STATUS_SUCCESS);
    ggml_backend_tensor_get(result,tmp.data(),0,ggml_nbytes(result));
    for(int i=0;i<m;i++) for(int j=0;j<n;j++) dst[i*n+j]+=tmp[j*m+i];
#ifdef CHECK_PRODUCTS
    double diff=0,norm=0;
    for(int i=0;i<m;i++) for(int j=0;j<n;j++){
        diff+=pow(tmp[j*m+i]-reference[i*n+j],2);
        norm+=pow(reference[i*n+j],2);
    }
    if(diff>1e-8*norm) cerr<<"matrix mismatch "<<m<<" "<<n<<" "<<k<<" "<<sqrt(diff/norm)<<endl;
#endif
    ggml_backend_buffer_free(buf);

#else
    cblas_sgemm(CblasRowMajor,trans?CblasTrans:CblasNoTrans,CblasNoTrans,m,n,k,
                1,a,trans?m:k,b,n,1,dst,n);
#endif
}
static Signal conv(const Signal &a,ggml_tensor *w,ggml_tensor *bias,const J &attrs,bool up){
    check(w && w->type==GGML_TYPE_F32 && attrs.at("group")==1);
    int k=w->ne[0], in=a.c, out=w->ne[up?1:2];
    int s=attrs.at("strides")[0],p=attrs.at("pads")[0],d=attrs.at("dilations")[0];
    check(w->ne[up?2:1]==in && s>0 && d>0 && attrs.at("pads")[1]==p);
    int t=up ? (a.t-1)*s-2*p+d*(k-1)+1 : (a.t+2*p-d*(k-1)-1)/s+1;
    Signal y(out,t);
    if(bias){
        check(ggml_nelements(bias)==out && bias->type==GGML_TYPE_F32);
        for(int o=0;o<out;o++) fill_n(y.x.data()+o*t,t,((float*)bias->data)[o]);
    }
    const float *weights=(float*)w->data;
    if(up){
        vector<float> col(out*k*a.t);
        product(true,out*k,a.t,in,weights,a.x.data(),col.data());
        for(int o=0;o<out;o++) for(int j=0;j<k;j++) for(int i=0;i<a.t;i++){
            int pos=i*s-p+j*d;
            if(pos>=0 && pos<t) y.x[o*t+pos]+=col[(o*k+j)*a.t+i];
        }
    }else{
        vector<float> col(in*k*t);
        for(int m=0;m<in*k;m++) for(int i=0;i<t;i++){
            int pos=i*s-p+(m%k)*d;
            if(pos>=0 && pos<a.t) col[m*t+i]=a.x[(m/k)*a.t+pos];
        }
        product(false,out,t,in*k,weights,col.data(),y.x.data());
    }
    return y;
}
static Signal decode(ggml_context *ctx,const J &graph,Signal z,Signal voice){
    map<string,Signal> values;
    values["/Mul_7_output_0"]=move(z);
    values["/Unsqueeze_output_0"]=move(voice);
    auto weight=[&](string key){
        return ggml_get_tensor(ctx,graph.at("params").at(key).get<string>().c_str());
    };
    map<string,int> uses;
    for(auto &node:graph.at("nodes")) for(auto &name:node[1]) uses[name.get<string>()]++;
    for(auto &node:graph.at("nodes")){
        string op=node[0], dest=node[2][0];
        auto &args=node[1], &attrs=node[3];
        Signal y;
        if(op=="Constant"){
            y=Signal(1,1);
            auto &v=attrs.at("value");
            y.x[0]=(v.is_array()?v.at(0):v).get<float>();
        }else{
            auto &a=values.at(args[0].get<string>());
            if(op=="Conv"||op=="ConvTranspose")
                y=conv(a,weight(args[1]),args.size()>2?weight(args[2]):nullptr,attrs,op=="ConvTranspose");
            else{
                y=a;
                if(op=="Add"||op=="Div"){
                    auto &b=values.at(args[1].get<string>());
                    check((b.t==1||b.t==a.t)&&(b.c==1||b.c==a.c));
                    for(int i=0;i<a.c*a.t;i++){
                        float v=b.x[(i/a.t%b.c)*b.t+i%b.t];
                        y.x[i]=op=="Add"?a.x[i]+v:a.x[i]/v;
                    }
                }else if(op=="LeakyRelu"){
                    float alpha=attrs.value("alpha",0.01f);
                    for(float &v:y.x) if(v<0) v*=alpha;
                }else if(op=="Tanh"){for(float &v:y.x) v=tanhf(v);}
                else check(op=="Unsqueeze" && dest=="output");
            }
        }
        values[dest]=move(y);
        for(auto &key:args) if(--uses[key.get<string>()]==0) values.erase(key.get<string>());
    }
    return move(values.at("output"));
}
#if defined(MULTI8_FRONT) || defined(MULTI8_JNI)
#include "multi8_front.hpp"
#endif
#ifdef MULTI8_JNI
#include <jni.h>
struct VoiceDecoder {
    ggml_context *ctx=nullptr;
    gguf_context *file=nullptr;
    unique_ptr<VoiceDecoder> encoder;
    mt19937 rng{42};
    Weights weights;
    J graph;
    ~VoiceDecoder(){ if(file) gguf_free(file); if(ctx) ggml_free(ctx); }
};
#define JNI_FN(name) Java_pl_gov_obywatel_android_Multi8Native_##name
// Weighted speaker lookup: W[channels,8] x mixture[8,1] -> embedding.
extern "C" JNIEXPORT jfloatArray JNICALL JNI_FN(speakerVector)(JNIEnv *e,jobject,jfloatArray table,jfloatArray mix){
    try{
        const int count=e->GetArrayLength(table);
        check(count==8*512 && e->GetArrayLength(mix)==8);
        vector<float> rows(count), weights(8), result(512);
        e->GetFloatArrayRegion(table,0,count,rows.data());
        e->GetFloatArrayRegion(mix,0,8,weights.data());
        if(e->ExceptionCheck()) return nullptr;
        product(true,512,1,8,rows.data(),weights.data(),result.data());
        auto out=e->NewFloatArray(512);
        if(out) e->SetFloatArrayRegion(out,0,512,result.data());
        return out;
    } catch(...){ return nullptr; }
}
extern "C" JNIEXPORT jlong JNICALL JNI_FN(openModel)(JNIEnv *e,jobject,jstring path){
    try{
        auto d=make_unique<VoiceDecoder>();
        auto p=e->GetStringUTFChars(path,nullptr);
        if(!p) return 0;
        d->file=gguf_init_from_file(p,{false,&d->ctx});
        e->ReleaseStringUTFChars(path,p);
        check(d->file && d->ctx);
        auto id=gguf_find_key(d->file,"piper.graph");
        check(id>=0);
        d->graph=J::parse(gguf_get_val_str(d->file,id));
        return reinterpret_cast<jlong>(d.release());
    }catch(...){return 0;}
}
extern "C" JNIEXPORT void JNICALL JNI_FN(cpuMode)(JNIEnv*,jobject,jboolean cpu){
    multi8Cpu=cpu;
}
extern "C" JNIEXPORT jfloatArray JNICALL JNI_FN(speakGraph)(JNIEnv *e,jobject,jlong ptr,jstring path,
    jintArray input,jint sid,jfloatArray scales,jfloatArray mix){
    try{
        auto d=reinterpret_cast<VoiceDecoder*>(ptr);
        int n=e->GetArrayLength(input);
        check(d && n>0 && n<=512 && sid>=0 && sid<8 && e->GetArrayLength(scales)==3);
        if(!d->encoder){
            auto enc=make_unique<VoiceDecoder>();
            auto p=e->GetStringUTFChars(path,nullptr);
            if(!p)return nullptr;
            enc->file=gguf_init_from_file(p,{false,&enc->ctx});
            e->ReleaseStringUTFChars(path,p);
            check(enc->file && enc->ctx);
            auto key=gguf_find_key(enc->file,"piper.front");
            check(key>=0);
            enc->graph=J::parse(gguf_get_val_str(enc->file,key));
            d->encoder=move(enc);
        }
        auto &enc=*d->encoder;
        vector<jint> ids(n);F params(3),embedding;
        e->GetIntArrayRegion(input,0,n,ids.data());
        e->GetFloatArrayRegion(scales,0,3,params.data());
        if(e->ExceptionCheck())return nullptr;
        if(mix){
            check(e->GetArrayLength(mix)==8);
            F w(8);
            e->GetFloatArrayRegion(mix,0,8,w.data());
            if(e->ExceptionCheck())return nullptr;
            auto key=enc.graph.at("params").at("emb_g.weight")[0].get<string>();
            auto table=ggml_get_tensor(enc.ctx,key.c_str());
            check(table && ggml_nelements(table)==4096);
            embedding.resize(512);
            product(true,512,1,8,(float*)table->data,w.data(),embedding.data());
        }
        auto pair=front(enc.ctx,enc.graph,D(ids.begin(),ids.end()),sid,params,d->rng,embedding);
        int frames=pair.first.d.back();
        check(frames>0 && frames<=1024 && pair.first.size()==192*frames && pair.second.size()==512);
        Signal z(192,frames),v(512,1);
        z.x=move(pair.first.x);v.x=move(pair.second.x);
        resident=&d->weights;
        auto y=decode(d->ctx,d->graph,move(z),move(v));
        resident=nullptr;
        check(y.x.size()==size_t(frames)*256);
        auto out=e->NewFloatArray(y.x.size());
        if(out)e->SetFloatArrayRegion(out,0,y.x.size(),y.x.data());
        return out;
    }catch(const exception &ex){
        resident=nullptr;
        if(!e->ExceptionCheck())e->ThrowNew(e->FindClass("java/lang/IllegalStateException"),ex.what());
        return nullptr;
    }catch(...){resident=nullptr;return nullptr;}
}
extern "C" JNIEXPORT void JNICALL JNI_FN(releaseModel)(JNIEnv*,jobject,jlong ptr){
    delete reinterpret_cast<VoiceDecoder*>(ptr);
}
extern "C" JNIEXPORT jfloatArray JNICALL JNI_FN(renderModel)(JNIEnv *e,jobject,jlong ptr,jfloatArray latent,jfloatArray speaker){
    try{
        auto d=reinterpret_cast<VoiceDecoder*>(ptr);
        int size=e->GetArrayLength(latent);
        check(d && size%192==0 && size>0 && size<=192*1024 && e->GetArrayLength(speaker)==512);
        Signal z(192,size/192),v(512,1);
        e->GetFloatArrayRegion(latent,0,size,z.x.data());
        e->GetFloatArrayRegion(speaker,0,512,v.x.data());
        if(e->ExceptionCheck()) return nullptr;
        resident=&d->weights;
        auto y=decode(d->ctx,d->graph,move(z),move(v));
        resident=nullptr;
        auto out=e->NewFloatArray(y.x.size());
        if(out) e->SetFloatArrayRegion(out,0,y.x.size(),y.x.data());
        return out;
    }catch(...){resident=nullptr;return nullptr;}
}
#else
#ifdef MULTI8_FRONT
int main(){
    ggml_context *ctx=nullptr;
    auto f=gguf_init_from_file("front.gguf",{false,&ctx});
    check(f&&ctx);
    auto g=J::parse(gguf_get_val_str(f,gguf_find_key(f,"piper.front")));
    mt19937 rng(42);
    ggml_context *dc=nullptr;
    auto df=gguf_init_from_file("out/multi8-decoder.gguf",{false,&dc});
    check(df&&dc);
    auto dg=J::parse(gguf_get_val_str(df,gguf_find_key(df,"piper.graph")));
    for(int i=0;i<3;i++){
        string n=to_string(i);
        J spec;ifstream("case"+n)>>spec;
        auto out=front(ctx,g,spec[0].get<D>(),i,{0,1,0},rng);
        ifstream ref("expected"+n,ios::binary);
        cerr<<"frames "<<out.first.d.back()<<" expected "<<spec[2]<<endl;
        check(out.first.d.back()==spec[2]);
        for(auto *t:{&out.first,&out.second}){
            double err=0,norm=0;
            for(float x:t->x){float a;check(bool(ref.read((char*)&a,4)));err+=pow(a-x,2);norm+=a*a;}
            cerr<<"front error "<<sqrt(err/norm)<<endl;
            check(err<0.0001*norm);
        }
        if(i==0){
            Signal z(192,out.first.d.back()),voice(512,1);
            z.x=move(out.first.x);voice.x=move(out.second.x);
            auto audio=decode(dc,dg,move(z),move(voice));
            check(audio.x.size()==spec[2].get<int>()*256u);
            double diff=0,power=0;
            for(float x:audio.x){float a;check(bool(ref.read((char*)&a,4)));diff+=pow(x-a,2);power+=a*a;}
            cerr<<"PCM relative "<<sqrt(diff/power)<<endl;
            check(diff<0.0001*power);
        }
    }
    gguf_free(df);ggml_free(dc);
    gguf_free(f);ggml_free(ctx);
}
#else
int main(int argc,char **argv){
    check(argc==4);
    ggml_context *ctx=nullptr;
    auto *file=gguf_init_from_file(argv[1],{false,&ctx});
    check(file && ctx);
    auto id=gguf_find_key(file,"piper.graph");
    check(id>=0);
    int frames=stoi(argv[2]);
    check(frames>0 && frames<=7751);
    Signal z(192,frames),v(512,1);
    ifstream in(argv[3],ios::binary);
    for(auto *a:{&z,&v}) check(bool(in.read((char*)a->x.data(),a->x.size()*4)));
    Signal pcm=decode(ctx,J::parse(gguf_get_val_str(file,id)),move(z),move(v));
    check(pcm.x.size()==size_t(frames)*256);
    check(bool(cout.write((char*)pcm.x.data(),pcm.x.size()*4)));
    gguf_free(file);
    ggml_free(ctx);
}

#endif

#endif
