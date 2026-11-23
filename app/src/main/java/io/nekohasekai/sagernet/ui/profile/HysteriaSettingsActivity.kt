package io.nekohasekai.sagernet.ui.profile

import android.os.Bundle
import android.widget.Toast
import androidx.preference.EditTextPreference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import io.nekohasekai.sagernet.Key
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.preference.EditTextPreferenceModifiers
import io.nekohasekai.sagernet.fmt.hysteria.HysteriaBean
import io.nekohasekai.sagernet.fmt.hysteria.normalizedHysteria2Pin
import io.nekohasekai.sagernet.ktx.applyDefaultValues
import moe.matsuri.nb4a.proxy.PreferenceBinding
import moe.matsuri.nb4a.proxy.PreferenceBindingManager
import moe.matsuri.nb4a.proxy.Type
import moe.matsuri.nb4a.ui.SimpleMenuPreference

class HysteriaSettingsActivity : ProfileSettingsActivity<HysteriaBean>() {

    private val advanced = PreferenceBindingManager().apply {
        for (field in listOf("hopIntervalMax", "geckoMinPacketSize", "geckoMaxPacketSize")) {
            add(PreferenceBinding(Type.TextToInt, field))
        }
        for (field in listOf("obfsType", "bbrProfile", "network", "certificatePublicKeySha256", "pinSHA256", "echConfig")) {
            add(PreferenceBinding(Type.Text, field))
        }
    }

    override fun createEntity() = HysteriaBean().applyDefaultValues()

    override fun HysteriaBean.init() {
        DataStore.profileName = name
        DataStore.protocolVersion = protocolVersion
        DataStore.serverAddress = serverAddress
        DataStore.serverPorts = serverPorts
        DataStore.serverObfs = obfuscation
        DataStore.serverAuthType = authPayloadType
        DataStore.serverProtocolInt = protocol
        DataStore.serverPassword = authPayload
        DataStore.serverSNI = sni
        DataStore.serverALPN = alpn
        DataStore.serverCertificates = caText
        DataStore.serverAllowInsecure = allowInsecure
        DataStore.serverUploadSpeed = uploadMbps
        DataStore.serverDownloadSpeed = downloadMbps
        DataStore.serverStreamReceiveWindow = streamReceiveWindow
        DataStore.serverConnectionReceiveWindow = connectionReceiveWindow
        DataStore.serverDisableMtuDiscovery = disableMtuDiscovery
        DataStore.serverHopInterval = hopInterval
        advanced.writeToCacheAll(this)
    }

    override fun HysteriaBean.serialize() {
        name = DataStore.profileName
        protocolVersion = DataStore.protocolVersion
        serverAddress = DataStore.serverAddress
        serverPorts = DataStore.serverPorts
        obfuscation = DataStore.serverObfs
        authPayloadType = DataStore.serverAuthType
        authPayload = DataStore.serverPassword
        protocol = DataStore.serverProtocolInt
        sni = DataStore.serverSNI
        alpn = DataStore.serverALPN
        caText = DataStore.serverCertificates
        allowInsecure = DataStore.serverAllowInsecure
        uploadMbps = DataStore.serverUploadSpeed
        downloadMbps = DataStore.serverDownloadSpeed
        streamReceiveWindow = DataStore.serverStreamReceiveWindow
        connectionReceiveWindow = DataStore.serverConnectionReceiveWindow
        disableMtuDiscovery = DataStore.serverDisableMtuDiscovery
        hopInterval = DataStore.serverHopInterval
        advanced.fromCacheAll(this)
        pinSHA256 = pinSHA256.normalizedHysteria2Pin()
        if (protocolVersion == 2) protocol = HysteriaBean.PROTOCOL_UDP
    }

    override fun PreferenceFragmentCompat.createPreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        addPreferencesFromResource(R.xml.hysteria_preferences)
        advanced.setPreferenceFragment(this)

        val authType = findPreference<SimpleMenuPreference>(Key.SERVER_AUTH_TYPE)!!
        val authPayload = findPreference<EditTextPreference>(Key.SERVER_PASSWORD)!!
        authType.setOnPreferenceChangeListener { _, newValue ->
            authPayload.isVisible = newValue != "${HysteriaBean.TYPE_NONE}"
            true
        }

        val protocol = findPreference<SimpleMenuPreference>(Key.SERVER_PROTOCOL)!!
        val obfsType = findPreference<SimpleMenuPreference>("obfsType")!!
        val obfsPassword = findPreference<EditTextPreference>(Key.SERVER_OBFS)!!
        val hy2 = findPreference<PreferenceCategory>("hysteria2Advanced")!!
        val geckoOptions = listOf("geckoMinPacketSize", "geckoMaxPacketSize").map {
            findPreference<EditTextPreference>(it)!!.apply {
                setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
            }
        }
        var currentVersion = DataStore.protocolVersion
        fun updateObfuscation(type: String) {
            obfsPassword.isVisible = currentVersion == 1 || type.isNotEmpty()
            geckoOptions.forEach { it.isVisible = type == "gecko" }
        }
        obfsType.setOnPreferenceChangeListener { _, value ->
            updateObfuscation(value.toString())
            true
        }
        fun updateVersion(version: Int) {
            currentVersion = version
            val isHysteria2 = version == 2
            authType.isVisible = !isHysteria2
            authPayload.isVisible = isHysteria2 || authType.value != "${HysteriaBean.TYPE_NONE}"
            protocol.isVisible = !isHysteria2
            hy2.isVisible = isHysteria2
            authPayload.setTitle(if (isHysteria2) R.string.password else R.string.hysteria_auth_payload)
            updateObfuscation(obfsType.value.orEmpty())
        }
        findPreference<SimpleMenuPreference>(Key.PROTOCOL_VERSION)!!.setOnPreferenceChangeListener { _, newValue ->
            updateVersion(newValue.toString().toIntOrNull() ?: 1)
            true
        }
        updateVersion(DataStore.protocolVersion)

        findPreference<EditTextPreference>(Key.SERVER_UPLOAD_SPEED)!!.apply {
            setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        }
        findPreference<EditTextPreference>(Key.SERVER_DOWNLOAD_SPEED)!!.apply {
            setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        }
        findPreference<EditTextPreference>(Key.SERVER_STREAM_RECEIVE_WINDOW)!!.apply {
            setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        }
        findPreference<EditTextPreference>(Key.SERVER_CONNECTION_RECEIVE_WINDOW)!!.apply {
            setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        }

        findPreference<EditTextPreference>(Key.SERVER_PASSWORD)!!.apply {
            summaryProvider = PasswordSummaryProvider
        }
        findPreference<EditTextPreference>(Key.SERVER_OBFS)!!.apply {
            summaryProvider = PasswordSummaryProvider
        }

        findPreference<EditTextPreference>(Key.SERVER_HOP_INTERVAL)!!.apply {
            setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        }
        findPreference<EditTextPreference>("hopIntervalMax")!!
            .setOnBindEditTextListener(EditTextPreferenceModifiers.Number)

        findPreference<EditTextPreference>("pinSHA256")!!.setOnPreferenceChangeListener { _, value ->
            runCatching { (value as String).normalizedHysteria2Pin() }.onFailure {
                Toast.makeText(
                    this@HysteriaSettingsActivity, R.string.protocol_hysteria2_pin_hint, Toast.LENGTH_LONG
                ).show()
            }.isSuccess
        }
    }

}
