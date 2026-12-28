// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import pl.gov.obywatel.android.network.tor.*
import pl.gov.obywatel.android.network.studiaonline.StudiaOnlineCredentialStore

/** Only used inside the explicitly password-protected portable archive. */
internal object ProtectedAccounts {
    const val FIELD = "protectedServiceAccountsV1"

    fun collect(context: Context): String {
        val root = JSONObject().put("version", 1)
        MailAccountStore.load(context)?.let { c ->
            root.put("mail", JSONObject().put("address", c.address).put("login", c.login)
                .put("pop3Host", c.pop3Host).put("pop3Port", c.pop3Port)
                .put("smtpHost", c.smtpHost).put("smtpPort", c.smtpPort)
                .put("smtpStartTls", c.smtpStartTls).put("imapHost", c.imapHost).put("imapPort", c.imapPort)
                .put("imapMode", c.imapPasswordMode.name).put("smtpMode", c.smtpPasswordMode.name)
                .put("password", requireNotNull(MailAccountStore.password(context, c))))
        }
        NextcloudAccountStore.load(context)?.let {
            root.put("nextcloud", JSONObject().put("server", it.server).put("login", it.login)
                .put("appPassword", it.appPassword))
        }
        val api = JSONObject()
        val store = CommunicationApiCredentialStore.device
        CommunicationApiService.entries.forEach { service ->
            store.savedEndpoint(context, service)?.let { endpoint ->
                val account = requireNotNull(store.loadForEndpoint(context, service, endpoint))
                api.put(service.name, JSONObject().put("endpoint", account.endpoint)
                    .put("kind", service.kind.name).put("secret", account.secret))
            }
        }
        root.put("api", api)
        StudiaOnlineCredentialStore(context).load()?.let {
            try {
                root.put("studia", JSONObject().put("username", it.username).put("password", String(it.password)))
            } finally { it.password.fill('\u0000') }
        }
        val clients = JSONArray()
        TorClientRegistry.load(context).forEach {
            clients.put(JSONObject().put("id", it.id).put("name", it.name).put("host", it.host)
                .put("port", it.port).put("enabled", it.enabled))
        }
        root.put("tor", JSONObject().put("clients", clients).put("active", TorClientRegistry.activeId(context))
            .put("mode", DownloadConnectionSettings.get(context).name)
            .put("region", TorExitRegionSettings.get(context).name)
            .put("agent", DownloadUserAgentSettings.profile(context).name)
            .put("custom", DownloadUserAgentSettings.customValue(context)))
        return root.toString().also { plan(it) }
    }

    // Validate all sections before performing any write. Absent accounts remain unchanged.
    fun plan(raw: String): (Context) -> Unit {
        require(raw.length in 1..1_048_576)
        val root = JSONObject(raw)
        require(root.getInt("version") == 1)
        val mail = root.optJSONObject("mail")
        val config = mail?.let {
            MailAccountConfig(it.getString("address"), it.getString("login"), it.getString("pop3Host"),
                it.getString("pop3Port"), it.getString("smtpHost"), it.getString("smtpPort"),
                it.getBoolean("smtpStartTls"), it.getString("imapHost"), it.getString("imapPort"),
                ImapPasswordMode.valueOf(it.getString("imapMode")),
                SmtpPasswordMode.valueOf(it.getString("smtpMode"))).validated()
        }
        val password = mail?.getString("password")?.also { require(it.isNotEmpty()) }
        val next = root.optJSONObject("nextcloud")?.let {
            NextcloudAccount(it.getString("server"), it.getString("login"), it.getString("appPassword"))
        }
        val api = root.getJSONObject("api")
        val services = api.keys().asSequence().map { key ->
            val service = CommunicationApiService.valueOf(key)
            val item = api.getJSONObject(key)
            require(item.getString("kind") == service.kind.name)
            CommunicationApiProfile(service, item.getString("endpoint"), item.getString("secret"))
        }.toList()
        val studia = root.optJSONObject("studia")
        studia?.let { require(it.getString("username").isNotBlank() && it.getString("password").isNotEmpty()) }
        val tor = root.getJSONObject("tor")
        val mode = DownloadConnectionMode.valueOf(tor.getString("mode"))
        val region = TorExitRegion.valueOf(tor.getString("region"))
        val agent = DownloadUserAgentProfile.valueOf(tor.getString("agent"))
        val custom = tor.getString("custom")
        require(custom.length <= 512 && '\n' !in custom && '\r' !in custom)
        val array = tor.getJSONArray("clients")
        val clients = List(array.length()) { index ->
            val item = array.getJSONObject(index)
            TorClientProfile(item.getString("id"), item.getString("name"), item.getString("host"),
                item.getInt("port"), item.getBoolean("enabled")).also {
                require(it.name.isNotBlank() && it.id.isNotBlank())
                it.endpoint()
            }
        }
        require(clients.distinctBy { it.id }.size == clients.size)
        val active = tor.getString("active")
        return { context ->
            if (config != null) {
                MailAccountStore.save(context, config, requireNotNull(password))
                check(MailAccountStore.load(context) == config && MailAccountStore.password(context, config) == password)
            }
            next?.let {
                NextcloudAccountStore.save(context, it)
                val restored = requireNotNull(NextcloudAccountStore.load(context))
                check(restored.login == it.login && restored.appPassword == it.appPassword &&
                    NextcloudUrls.base(restored.server) == NextcloudUrls.base(it.server))
            }
            services.forEach { CommunicationApiCredentialStore.device.save(context, it) }
            studia?.let {
                val secret = it.getString("password").toCharArray()
                val store = StudiaOnlineCredentialStore(context)
                try {
                    store.save(it.getString("username"), secret)
                    val saved = requireNotNull(store.load())
                    try { check(saved.username == it.getString("username") && saved.password.contentEquals(secret)) }
                    finally { saved.password.fill('\u0000') }
                } finally { secret.fill('\u0000') }
            }
            TorClientRegistry.restore(context, clients, active)
            DownloadConnectionSettings.set(context, mode)
            TorExitRegionSettings.set(context, region)
            DownloadUserAgentSettings.restore(context, agent, custom)
            check(DownloadConnectionSettings.get(context) == mode && TorExitRegionSettings.get(context) == region)
        }
    }
}
