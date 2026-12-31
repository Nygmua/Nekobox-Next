// SPDX-License-Identifier: GPL-3.0-or-later
package io.nekohasekai.sagernet.ui.profile

import android.os.Bundle
import android.text.InputType
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreference
import io.nekohasekai.sagernet.Key
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.preference.EditTextPreferenceModifiers
import io.nekohasekai.sagernet.fmt.mihomo.MihomoProfileForm
import io.nekohasekai.sagernet.ktx.onMainDispatcher
import libcore.Libcore
import moe.matsuri.nb4a.proxy.config.ConfigBean
import moe.matsuri.nb4a.ui.SimpleMenuPreference

class MihomoSettingsActivity : ProfileSettingsActivity<ConfigBean>() {

    companion object {
        const val EXTRA_INITIAL_PROTOCOL = "mihomo_protocol"
    }

    private fun key(field: String) = "mihomo_$field"
    private val cache get() = DataStore.profileCacheStore

    override fun createEntity(): ConfigBean {
        val initialProtocol = intent?.getStringExtra(EXTRA_INITIAL_PROTOCOL)
            ?.takeIf { it in MihomoProfileForm.protocols }
            ?: "trusttunnel"
        return ConfigBean().apply {
            type = 1
            config = MihomoProfileForm.newConfig(initialProtocol)
        }
    }

    override fun ConfigBean.init() {
        DataStore.profileName = name
        DataStore.serverConfig = config
        MihomoProfileForm.open(config)?.fields()?.forEach { (field, value) ->
            if (field in booleanFields) {
                cache.putBoolean(key(field), value.equals("true", ignoreCase = true))
            } else {
                cache.putString(key(field), value)
            }
        }
    }

    override fun ConfigBean.serialize() {
        name = DataStore.profileName
        config = DataStore.serverConfig
        type = 1
        serverAddress = cache.getString(key("server")).orEmpty().trim()
        serverPort = cache.getString(key("port"))?.toIntOrNull() ?: 443
    }

    override suspend fun saveAndExit() {
        try {
            val form = checkNotNull(MihomoProfileForm.open(DataStore.serverConfig))
            val values = form.fields().mapValues { (field, original) ->
                if (field in booleanFields) {
                    cache.getBoolean(key(field), original.equals("true", ignoreCase = true)).toString()
                } else {
                    cache.getString(key(field)) ?: original
                }
            }
            val updated = form.update(values, DataStore.profileName)
            Libcore.validateMihomoConfig(updated)
            DataStore.serverConfig = updated
        } catch (e: Exception) {
            onMainDispatcher {
                Toast.makeText(
                    this@MihomoSettingsActivity,
                    e.message?.takeIf(String::isNotBlank) ?: getString(R.string.protocol_mihomo_invalid),
                    Toast.LENGTH_LONG
                ).show()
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
                key = this@MihomoSettingsActivity.key(field)
                setTitle(title)
                if (secret) {
                    summaryProvider = PasswordSummaryProvider
                    setOnBindEditTextListener {
                        it.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                        it.setSingleLine()
                    }
                } else {
                    summaryProvider = EditTextPreference.SimpleSummaryProvider.getInstance()
                }
                addPreference(this)
            }

        fun PreferenceCategory.menu(field: String, @StringRes title: Int, choices: Array<String>) =
            SimpleMenuPreference(context).apply {
                key = this@MihomoSettingsActivity.key(field)
                setTitle(title)
                entries = choices.map { it.ifEmpty { getString(R.string.not_set) } }.toTypedArray()
                entryValues = choices
                summaryProvider = ListPreference.SimpleSummaryProvider.getInstance()
                addPreference(this)
            }

        fun PreferenceCategory.toggle(field: String, @StringRes title: Int) =
            SwitchPreference(context).apply {
                key = this@MihomoSettingsActivity.key(field)
                setTitle(title)
                addPreference(this)
            }

        val serverCat = category(R.string.proxy_cat)
        val protocol = serverCat.menu("protocol", R.string.protocol, MihomoProfileForm.protocols).apply {
            entries = MihomoProfileForm.protocols.map { proto ->
                when (proto) {
                    "tsubasa" -> "Tsubasa v2 Streams (Alpha)"
                    "trusttunnel" -> "TrustTunnel"
                    "sudoku" -> "Sudoku"
                    "shadowquic" -> "ShadowQUIC"
                    "masque" -> "MASQUE"
                    "snell" -> "Snell"
                    "wireguard" -> "AmneziaWG (WireGuard)"
                    "ssr" -> "ShadowsocksR (SSR)"
                    else -> proto
                }
            }.toTypedArray()
        }
        protocol.isEnabled = DataStore.editingId == 0L
        serverCat.text("server", R.string.server_address)
        serverCat.text("port", R.string.server_port).setOnBindEditTextListener(EditTextPreferenceModifiers.Port)

        val username = serverCat.text("username", R.string.username)
        val password = serverCat.text("password", R.string.password, secret = true)
        val sudokuKey = serverCat.text("key", R.string.protocol_sudoku_key, secret = true)
        val snellPsk = serverCat.text("psk", R.string.protocol_snell_psk, secret = true)
        val privateKey = serverCat.text("privateKey", R.string.ssh_private_key, secret = true).apply {
            setOnBindEditTextListener {
                it.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                it.isSingleLine = false
                it.maxLines = 6
            }
        }
        val publicKey = serverCat.text("publicKey", R.string.wireguard_public_key).apply {
            setOnBindEditTextListener {
                it.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                it.isSingleLine = false
                it.maxLines = 6
            }
        }
        val awgPsk = serverCat.text("awgPsk", R.string.wireguard_psk, secret = true)

        val protoCat = category(R.string.protocol_advanced)
        val udp = protoCat.toggle("udp", R.string.protocol_mihomo_udp)
        val quic = protoCat.toggle("quic", R.string.protocol_trusttunnel_quic)
        val healthCheck = protoCat.toggle("healthCheck", R.string.protocol_trusttunnel_health_check)
        val cc = protoCat.menu("cc", R.string.tuic_congestion_controller, MihomoProfileForm.congestionControls)
        val cwnd = protoCat.text("cwnd", R.string.protocol_mihomo_cwnd).apply {
            setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        }
        val bbrProfile = protoCat.menu("bbrProfile", R.string.protocol_bbr_profile, arrayOf("", "standard", "conservative", "aggressive"))
        val zeroRtt = protoCat.toggle("zeroRtt", R.string.tuic_reduce_rtt)
        val udpOverStream = protoCat.toggle("udpOverStream", R.string.protocol_udp_over_stream)
        val disableMtu = protoCat.toggle("disableMtuDiscovery", R.string.protocol_disable_path_mtu)

        // Sudoku specific
        val aeadMethod = protoCat.menu("aeadMethod", R.string.protocol_sudoku_aead, MihomoProfileForm.sudokuAeadMethods)
        val tableType = protoCat.menu("tableType", R.string.protocol_sudoku_table, MihomoProfileForm.sudokuTableTypes)
        val customTable = protoCat.text("customTable", R.string.protocol_sudoku_custom_table)
        val paddingRate = protoCat.text("paddingRate", R.string.protocol_sudoku_padding_rate)
        val serverKey = protoCat.text("serverKey", R.string.protocol_sudoku_server_key)
        val pureDownlink = protoCat.toggle("pureDownlink", R.string.protocol_sudoku_pure_downlink)
        val httpMask = protoCat.toggle("httpMask", R.string.protocol_sudoku_http_mask)
        val httpMaskMode = protoCat.menu("httpMaskMode", R.string.protocol_sudoku_http_mask_mode, MihomoProfileForm.sudokuMaskModes)
        val httpMaskTls = protoCat.toggle("httpMaskTls", R.string.protocol_sudoku_http_mask_tls)
        val httpMaskHost = protoCat.text("httpMaskHost", R.string.protocol_sudoku_http_mask_host)
        val pathRoot = protoCat.text("pathRoot", R.string.protocol_sudoku_path_root)
        val multiplex = protoCat.menu("multiplex", R.string.protocol_sudoku_multiplex, MihomoProfileForm.sudokuMuxModes)

        // MASQUE specific
        val masqueNetwork = protoCat.menu(
            "masqueNetwork",
            R.string.protocol_masque_network,
            MihomoProfileForm.masqueNetworks
        )
        val ip = protoCat.text("ip", R.string.protocol_masque_ip)
        val ipv6 = protoCat.text("ipv6", R.string.protocol_masque_ipv6)
        val uri = protoCat.text("uri", R.string.protocol_masque_uri)
        val mtu = protoCat.text("mtu", R.string.mtu).apply {
            setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        }
        val remoteDns = protoCat.toggle("remoteDns", R.string.protocol_masque_remote_dns)
        val dns = protoCat.text("dns", R.string.protocol_masque_dns)

        // Snell specific
        val snellVersion = protoCat.menu("snellVersion", R.string.protocol_snell_version, MihomoProfileForm.snellVersions)
        val snellMode = protoCat.menu("snellMode", R.string.protocol_snell_mode, arrayOf("", "default", "unshaped", "unsafe-raw"))
        val snellObfs = protoCat.menu("snellObfs", R.string.protocol_obfs_type, MihomoProfileForm.snellObfsModes)
        val snellObfsHost = protoCat.text("snellObfsHost", R.string.protocol_xray_host)
        val reuse = protoCat.toggle("reuse", R.string.protocol_snell_reuse)

        // AmneziaWG specific
        val awgJc = protoCat.text("awgJc", R.string.protocol_awg_jc).apply {
            setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        }
        val awgJmin = protoCat.text("awgJmin", R.string.protocol_awg_jmin).apply {
            setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        }
        val awgJmax = protoCat.text("awgJmax", R.string.protocol_awg_jmax).apply {
            setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        }
        val awgS1 = protoCat.text("awgS1", R.string.protocol_awg_s1).apply {
            setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        }
        val awgS2 = protoCat.text("awgS2", R.string.protocol_awg_s2).apply {
            setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        }
        val awgH1 = protoCat.text("awgH1", R.string.protocol_awg_h1)
        val awgH2 = protoCat.text("awgH2", R.string.protocol_awg_h2)
        val awgH3 = protoCat.text("awgH3", R.string.protocol_awg_h3)
        val awgH4 = protoCat.text("awgH4", R.string.protocol_awg_h4)

        // ShadowsocksR specific
        val ssrCipher = protoCat.menu("ssrCipher", R.string.protocol_ssr_cipher, MihomoProfileForm.ssrCiphers)
        val ssrProtocol = protoCat.menu("ssrProtocol", R.string.protocol_ssr_protocol, MihomoProfileForm.ssrProtocols)
        val ssrProtocolParam = protoCat.text("ssrProtocolParam", R.string.protocol_ssr_protocol_param)
        val ssrObfs = protoCat.menu("ssrObfs", R.string.protocol_ssr_obfs, MihomoProfileForm.ssrObfsList)
        val ssrObfsParam = protoCat.text("ssrObfsParam", R.string.protocol_ssr_obfs_param)

        val tlsCat = category(R.string.security_settings)
        val sni = tlsCat.text("sni", R.string.sni)
        val alpn = tlsCat.text("alpn", R.string.alpn)
        val fingerprint = tlsCat.text("fingerprint", R.string.protocol_xray_fingerprint)
        val certFingerprint = tlsCat.text("certFingerprint", R.string.protocol_xray_cert_pin)
        val ech = tlsCat.text("ech", R.string.protocol_xray_ech)
        val skipCertVerify = tlsCat.toggle("skipCertVerify", R.string.allow_insecure)

        fun updateProtocol(proto: String) {
            val isTsubasa = proto == "tsubasa"
            val isTT = proto == "trusttunnel"
            val isSudoku = proto == "sudoku"
            val isSQ = proto == "shadowquic"
            val isMasque = proto == "masque"
            val isSnell = proto == "snell"
            val isAwg = proto == "wireguard"
            val isSsr = proto == "ssr"

            username.isVisible = isTT || isSQ
            password.isVisible = isTT || isSQ || isSsr || isTsubasa
            sudokuKey.isVisible = isSudoku
            snellPsk.isVisible = isSnell
            privateKey.isVisible = isMasque || isAwg
            publicKey.isVisible = isMasque || isAwg
            awgPsk.isVisible = isAwg

            udp.isVisible = isTT || isMasque || isSnell || isAwg || isSsr || isTsubasa
            quic.isVisible = isTT
            healthCheck.isVisible = isTT
            cc.isVisible = isTT || isSQ || isMasque
            cwnd.isVisible = isTT || isMasque
            bbrProfile.isVisible = isTT || isSQ || isMasque
            zeroRtt.isVisible = isSQ
            udpOverStream.isVisible = isSQ
            disableMtu.isVisible = isSQ

            listOf(
                aeadMethod, tableType, customTable, paddingRate, serverKey, pureDownlink,
                httpMask, httpMaskMode, httpMaskTls, httpMaskHost, pathRoot, multiplex
            ).forEach { it.isVisible = isSudoku }

            listOf(ip, ipv6, remoteDns, dns).forEach { it.isVisible = isMasque || isAwg }
            mtu.isVisible = isMasque || isAwg || isTsubasa
            masqueNetwork.isVisible = isMasque
            uri.isVisible = isMasque

            listOf(snellVersion, snellMode, snellObfs, snellObfsHost, reuse).forEach { it.isVisible = isSnell }

            listOf(
                awgJc, awgJmin, awgJmax, awgS1, awgS2, awgH1, awgH2, awgH3, awgH4
            ).forEach { it.isVisible = isAwg }

            listOf(
                ssrCipher, ssrProtocol, ssrProtocolParam, ssrObfs, ssrObfsParam
            ).forEach { it.isVisible = isSsr }

            tlsCat.isVisible = isTT || isSQ || isMasque
            sni.isVisible = isTT || isSQ || isMasque
            alpn.isVisible = isTT || isSQ
            fingerprint.isVisible = isTT
            certFingerprint.isVisible = isTT
            ech.isVisible = isTT
            skipCertVerify.isVisible = isTT || isMasque
        }

        updateProtocol(cache.getString(key("protocol")).orEmpty().ifBlank { "trusttunnel" })
        protocol.setOnPreferenceChangeListener { _, newValue ->
            updateProtocol(newValue.toString())
            true
        }
    }

    private val booleanFields = setOf(
        "skipCertVerify", "udp", "quic", "healthCheck", "zeroRtt",
        "udpOverStream", "disableMtuDiscovery", "pureDownlink",
        "httpMask", "httpMaskTls", "remoteDns", "reuse"
    )
}
