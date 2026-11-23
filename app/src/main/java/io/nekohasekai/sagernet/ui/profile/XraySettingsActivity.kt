package io.nekohasekai.sagernet.ui.profile

import android.os.Bundle
import android.text.InputType
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.preference.EditTextPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import io.nekohasekai.sagernet.Key
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.preference.EditTextPreferenceModifiers
import io.nekohasekai.sagernet.fmt.xray.XrayProfileForm
import io.nekohasekai.sagernet.ktx.onMainDispatcher
import libcore.Libcore
import moe.matsuri.nb4a.proxy.config.ConfigBean
import moe.matsuri.nb4a.ui.SimpleMenuPreference

class XraySettingsActivity : ProfileSettingsActivity<ConfigBean>() {

    private fun key(field: String) = "xray_$field"
    private val cache get() = DataStore.profileCacheStore

    override fun createEntity() = ConfigBean().apply {
        type = 1
        config = XrayProfileForm.newConfig()
    }

    override fun ConfigBean.init() {
        DataStore.profileName = name
        DataStore.serverConfig = config
        XrayProfileForm.open(config)?.fields()?.forEach { (field, value) ->
            cache.putString(key(field), value)
        }
    }

    override fun ConfigBean.serialize() {
        name = DataStore.profileName
        config = DataStore.serverConfig
        type = 1
        serverAddress = cache.getString(key("address")).orEmpty().trim()
        serverPort = cache.getString(key("port"))?.toIntOrNull() ?: 443
    }

    override suspend fun saveAndExit() {
        try {
            val form = checkNotNull(XrayProfileForm.open(DataStore.serverConfig))
            val values = form.fields().mapValues { (field, original) -> cache.getString(key(field)) ?: original }
            val updated = form.update(values)
            Libcore.validateXrayConfig(updated)
            DataStore.serverConfig = updated
        } catch (_: Exception) {
            onMainDispatcher {
                Toast.makeText(this@XraySettingsActivity, R.string.protocol_xray_invalid, Toast.LENGTH_LONG).show()
            }
            return
        }
        super.saveAndExit()
    }

    override fun PreferenceFragmentCompat.createPreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = requireContext()
        val screen = preferenceManager.createPreferenceScreen(context)
        preferenceScreen = screen
        screen.addPreference(EditTextPreference(context).apply {
            key = Key.PROFILE_NAME
            setTitle(R.string.profile_name)
            summaryProvider = EditTextPreference.SimpleSummaryProvider.getInstance()
        })

        fun category(@StringRes title: Int) = PreferenceCategory(context).apply {
            setTitle(title)
            screen.addPreference(this)
        }
        fun PreferenceCategory.text(field: String, @StringRes title: Int, secret: Boolean = false) =
            EditTextPreference(context).apply {
                key = this@XraySettingsActivity.key(field)
                setTitle(title)
                if (secret) {
                    summaryProvider = PasswordSummaryProvider
                    setOnBindEditTextListener {
                        it.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                        it.setSingleLine()
                    }
                } else if (field !in setOf("extra", "finalMask", "ech")) {
                    summaryProvider = EditTextPreference.SimpleSummaryProvider.getInstance()
                }
                addPreference(this)
            }
        fun PreferenceCategory.menu(field: String, @StringRes title: Int, choices: Array<String>) =
            SimpleMenuPreference(context).apply {
                key = this@XraySettingsActivity.key(field)
                setTitle(title)
                entries = choices
                entryValues = choices
                summaryProvider = androidx.preference.ListPreference.SimpleSummaryProvider.getInstance()
                addPreference(this)
            }

        val server = category(R.string.proxy_cat)
        val protocol = server.menu("protocol", R.string.protocol, XrayProfileForm.protocols)
        protocol.isEnabled = DataStore.editingId == 0L
        server.text("address", R.string.server_address)
        server.text("port", R.string.server_port).setOnBindEditTextListener(EditTextPreferenceModifiers.Port)
        val credential = server.text("credential", R.string.uuid, secret = true)
        val flow = server.text("flow", R.string.protocol_xray_flow)
        val encryption = server.text("encryption", R.string.protocol_xray_encryption)
        val cipher = server.text("cipher", R.string.protocol_xray_cipher)

        val transport = category(R.string.protocol_xray_transport)
        val network = transport.menu("network", R.string.protocol_xray_transport, XrayProfileForm.networks)
        val host = transport.text("host", R.string.protocol_xray_host)
        val path = transport.text("path", R.string.protocol_xray_path)
        val authority = transport.text("authority", R.string.protocol_xray_authority)
        val mode = transport.menu("mode", R.string.protocol_xray_mode, arrayOf("auto", "packet-up", "stream-up", "stream-one"))
        val extra = transport.text("extra", R.string.protocol_xray_extra)
        val mtu = transport.text("mtu", R.string.mtu)
        val tti = transport.text("tti", R.string.protocol_xray_kcp_tti)
        listOf(mtu, tti).forEach { it.setOnBindEditTextListener(EditTextPreferenceModifiers.Number) }
        transport.text("finalMask", R.string.protocol_xray_finalmask)

        val tls = category(R.string.protocol_xray_security)
        val security = tls.menu("security", R.string.protocol_xray_security, XrayProfileForm.securityModes)
        val sni = tls.text("sni", R.string.sni)
        val fingerprint = tls.text("fingerprint", R.string.protocol_xray_fingerprint)
        val tlsFields = listOf(
            tls.text("alpn", R.string.alpn),
            tls.text("pins", R.string.protocol_xray_cert_pin),
            tls.text("verifyNames", R.string.protocol_xray_verify_names),
            tls.text("ech", R.string.protocol_xray_ech),
        )
        val realityFields = listOf(
            tls.text("publicKey", R.string.protocol_xray_reality_key),
            tls.text("shortId", R.string.protocol_xray_reality_short_id),
            tls.text("spiderX", R.string.protocol_xray_spiderx),
            tls.text("mldsa", R.string.protocol_xray_mldsa),
        )

        fun updateProtocol(value: String) {
            credential.setTitle(if (value == "trojan") R.string.password else R.string.uuid)
            flow.isVisible = value == "vless"
            encryption.isVisible = value == "vless"
            cipher.isVisible = value == "vmess"
        }
        fun updateTransport(value: String) {
            host.isVisible = value in listOf("ws", "httpupgrade", "xhttp")
            path.isVisible = host.isVisible || value == "grpc"
            path.setTitle(if (value == "grpc") R.string.protocol_xray_service_name else R.string.protocol_xray_path)
            authority.isVisible = value == "grpc"
            mode.isVisible = value == "xhttp"
            extra.isVisible = mode.isVisible
            mtu.isVisible = value == "kcp"
            tti.isVisible = mtu.isVisible
        }
        fun updateSecurity(value: String) {
            sni.isVisible = value != "none"
            fingerprint.isVisible = sni.isVisible
            tlsFields.forEach { it.isVisible = value == "tls" }
            realityFields.forEach { it.isVisible = value == "reality" }
        }
        fun Preference.bindVisibility(update: (String) -> Unit) {
            update(cache.getString(key).orEmpty())
            setOnPreferenceChangeListener { _, value ->
                update(value.toString())
                true
            }
        }
        protocol.bindVisibility(::updateProtocol)
        network.bindVisibility(::updateTransport)
        security.bindVisibility(::updateSecurity)
    }
}
