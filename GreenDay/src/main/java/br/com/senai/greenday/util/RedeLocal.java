package br.com.senai.greenday.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Aceita somente endereços IPv4 privados RFC1918 para o servidor acessar dispositivos IoT locais. */
public final class RedeLocal {
    private static final Pattern IPV4 = Pattern.compile("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$");
    private RedeLocal() { }

    public static boolean ehRedeLocal(String ip) {
        if (ip == null) return false;
        Matcher matcher = IPV4.matcher(ip.trim());
        if (!matcher.matches()) return false;
        int[] octetos = new int[4];
        for (int i = 0; i < octetos.length; i++) {
            octetos[i] = Integer.parseInt(matcher.group(i + 1));
            if (octetos[i] > 255) return false;
        }
        int primeiro = octetos[0];
        int segundo = octetos[1];
        return primeiro == 10
                || (primeiro == 172 && segundo >= 16 && segundo <= 31)
                || (primeiro == 192 && segundo == 168);
    }
}
