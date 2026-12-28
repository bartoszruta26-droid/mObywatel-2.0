// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*

@Composable
internal fun backgroundTasks(): BackgroundTasks {
    val owner = LocalActivity.current as ComponentActivity
    return remember(owner) { ViewModelProvider(owner)[BackgroundTasks::class.java] }
}

// Owned by the activity, so closing a dialog or navigating never cancels a job.
internal class BackgroundTasks : ViewModel() {
    val scope get() = viewModelScope
    val generation = mutableStateOf<Job?>(null)
    val preview = mutableStateOf("")
    val generating = mutableStateOf(false)
    val pass = mutableIntStateOf(0)
    val assistantStatus = mutableStateOf("")
    var completedChat by mutableStateOf<String?>(null)
    var historyRevision by mutableIntStateOf(0)
    var mailJob by mutableStateOf<Job?>(null)
    var mailAccount by mutableStateOf("")
    var mailStatus by mutableStateOf("")
    var mailRevision by mutableIntStateOf(0)
    private var cloud: CloudSession? = null
    fun cloudSession(account: NextcloudAccount): CloudSession {
        val old = cloud
        if (old != null && old.matches(account)) return old
        resetCloud()
        return CloudSession(account, scope).also { cloud = it }
    }
    fun resetCloud() {
        cloud?.scope?.cancel()
        cloud = null
    }
    val catalogs = mutableMapOf<String, BackgroundCatalog>()

    fun syncMail(context: Context, config: MailAccountConfig, target: String?,
                 everyFolder: Boolean, older: Boolean, fullHistory: Boolean) {
        if (mailJob != null) return
        val app = context.applicationContext
        mailAccount = config.cacheIdentity()
        mailStatus = "Synchronizacja w tle…"
        val task = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val owner = currentCoroutineContext()[Job]
                withContext(Dispatchers.IO) {
                    val running = currentCoroutineContext()
                    check(MailAccountStore.load(app) == config)
                    val password = requireNotNull(MailAccountStore.password(app, config))
                    MailImapRepository.sync(app, config, password, target, everyFolder, older, fullHistory,
                        onFolder = { index, total, _ ->
                            running.ensureActive()
                            check(MailAccountStore.load(app) == config)
                            scope.launch {
                                if (mailJob === owner) mailStatus = "Synchronizacja w tle • folder $index/$total"
                            }
                        }) { running.ensureActive() }
                }
                mailStatus = "Synchronizacja zakończona."
            } catch (e: CancellationException) {
                mailStatus = "Przerwano synchronizację. Zachowano zapisane partie."
                throw e
            } catch (e: Exception) {
                mailStatus = incomingMailFailureMessage(e) + " Zachowano zapisane partie."
            } finally {
                mailRevision++
                mailJob = null
            }
        }
        mailJob = task
        task.start()
    }
}

internal class BackgroundCatalog {
    var job by mutableStateOf<Job?>(null)
    var status by mutableStateOf("")
    var titles by mutableStateOf<List<String>>(emptyList())
    fun start(scope: CoroutineScope, fetch: suspend () -> List<String>) {
        if (job != null) return
        status = "Synchronizacja w tle…"
        val task = scope.launch(start = CoroutineStart.LAZY) {
            try {
                titles = withContext(Dispatchers.IO) { fetch() }
                status = "Odświeżono listę • ${titles.size} pozycji"
            } catch (e: CancellationException) {
                status = "Przerwano synchronizację."
                throw e
            } catch (_: Exception) {
                status = "Nie odświeżono listy. Sprawdź połączenie i uprawnienia API."
            } finally { job = null }
        }
        job = task
        task.start()
    }
}

internal class CloudSession(private val owner: NextcloudAccount, parent: CoroutineScope) {
    val scope = CoroutineScope(parent.coroutineContext + SupervisorJob(parent.coroutineContext[Job]))
    fun matches(other: NextcloudAccount) = owner.server == other.server && owner.login == other.login &&
        owner.appPassword == other.appPassword
    val path = mutableStateOf(emptyList<String>())
    val entries = mutableStateOf(emptyList<CloudEntry>())
    val fileBusy = mutableStateOf(false)
    val fileStatus = mutableStateOf("")
    val link = mutableStateOf<GuestUrl?>(null)
    val linkName = mutableStateOf("")
    var loaded = false
    val tables = mutableStateOf<List<NextcloudTable>>(emptyList())
    val table = mutableStateOf<NextcloudTable?>(null)
    val columns = mutableStateOf<List<NextcloudTableColumn>>(emptyList())
    val rows = mutableStateOf<List<NextcloudTableRow>>(emptyList())
    val offset = mutableIntStateOf(0)
    val tableBusy = mutableStateOf(false)
    val tableStatus = mutableStateOf("")
    val tableLoaded = mutableStateOf(false)
    val refreshRequired = mutableStateOf(false)
    val modules = NextcloudModule.entries.associateWith { ModuleList() }
}

internal class ModuleList {
    var items by mutableStateOf<List<NextcloudItem>>(emptyList())
    var busy by mutableStateOf(false)
    var status by mutableStateOf("")
}
