package moe.matsuri.nb4a.proxy.config;

import androidx.annotation.NonNull;

import com.esotericsoftware.kryo.io.ByteBufferInput;
import com.esotericsoftware.kryo.io.ByteBufferOutput;
import com.google.gson.JsonObject;

import org.jetbrains.annotations.NotNull;

import io.nekohasekai.sagernet.fmt.KryoConverters;
import io.nekohasekai.sagernet.fmt.internal.InternalBean;
import moe.matsuri.nb4a.utils.JavaUtil;

public class ConfigBean extends InternalBean {

    public Integer type; // 0=config 1=outbound
    public String config;

    @Override
    public void initializeDefaultValues() {
        super.initializeDefaultValues();
        if (type == null) type = 0;
        if (config == null) config = "";
    }

    @Override
    public void serialize(ByteBufferOutput output) {
        output.writeInt(0);
        super.serialize(output);
        output.writeInt(type);
        output.writeString(config);
    }

    @Override
    public void deserialize(ByteBufferInput input) {
        int version = input.readInt();
        super.deserialize(input);
        type = input.readInt();
        config = input.readString();
    }

    @Override
    public String displayName() {
        if (JavaUtil.isNotBlank(name)) {
            return name;
        } else {
            return "Custom " + Math.abs(hashCode());
        }
    }

    public String displayType() {
        if (type != null && type == 1 && JavaUtil.isNotBlank(config)) {
            try {
                JsonObject json = JavaUtil.gson.fromJson(config, JsonObject.class);
                if (json != null && json.has("type")) {
                    String outboundType = json.get("type").getAsString();
                    if ("xray".equals(outboundType) && json.has("outbound")) {
                        JsonObject outbound = json.getAsJsonObject("outbound");
                        if (outbound != null && outbound.has("protocol")) {
                            return outbound.get("protocol").getAsString() + " (Xray)";
                        }
                    }
                    if ("mihomo".equals(outboundType) && json.has("proxy")) {
                        JsonObject proxy = json.getAsJsonObject("proxy");
                        if (proxy != null && proxy.has("type")) {
                            String proto = proxy.get("type").getAsString();
                            String label;
                            switch (proto.toLowerCase()) {
                                case "tsubasa":
                                    label = "Tsubasa v2 Streams";
                                    break;
                                case "trusttunnel":
                                    label = "TrustTunnel";
                                    break;
                                case "sudoku":
                                    label = "Sudoku";
                                    break;
                                case "shadowquic":
                                    label = "ShadowQUIC";
                                    break;
                                case "masque":
                                    label = "MASQUE";
                                    break;
                                case "snell":
                                    label = "Snell";
                                    break;
                                case "mieru":
                                    label = "Mieru";
                                    break;
                                case "wireguard":
                                    label = proxy.has("amnezia-wg-option") ? "AmneziaWG" : "WireGuard";
                                    break;
                                case "ssr":
                                    label = "ShadowsocksR";
                                    break;
                                case "ssh":
                                    label = "SSH";
                                    break;
                                case "tailscale":
                                    label = "Tailscale";
                                    break;
                                case "zerotier":
                                    label = "ZeroTier";
                                    break;
                                case "easytier":
                                    label = "EasyTier";
                                    break;
                                case "openvpn":
                                    label = "OpenVPN";
                                    break;
                                case "gost-relay":
                                    label = "GOST Relay";
                                    break;
                                default:
                                    label = proto;
                                    break;
                            }
                            return label + " (Mihomo)";
                        }
                    }
                    return outboundType + " (sing-box)";
                }
            } catch (Exception ignored) {
            }
        }
        return type != null && type == 0 ? "sing-box config" : "sing-box outbound";
    }

    @NotNull
    @Override
    public ConfigBean clone() {
        return KryoConverters.deserialize(new ConfigBean(), KryoConverters.serialize(this));
    }

    public static final Creator<ConfigBean> CREATOR = new CREATOR<ConfigBean>() {
        @NonNull
        @Override
        public ConfigBean newInstance() {
            return new ConfigBean();
        }

        @Override
        public ConfigBean[] newArray(int size) {
            return new ConfigBean[size];
        }
    };
}
