package br.com.senai.greenday.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RedeLocalTest {

    @Test
    void aceitaSomenteFaixasPrivadasIpv4() {
        assertTrue(RedeLocal.ehRedeLocal("10.0.0.20"));
        assertTrue(RedeLocal.ehRedeLocal("172.16.0.20"));
        assertTrue(RedeLocal.ehRedeLocal("172.31.255.254"));
        assertTrue(RedeLocal.ehRedeLocal("192.168.1.50"));
    }

    @Test
    void rejeitaEnderecosPublicosEInvalidos() {
        assertFalse(RedeLocal.ehRedeLocal("8.8.8.8"));
        assertFalse(RedeLocal.ehRedeLocal("172.32.0.1"));
        assertFalse(RedeLocal.ehRedeLocal("192.169.1.1"));
        assertFalse(RedeLocal.ehRedeLocal("127.0.0.1"));
        assertFalse(RedeLocal.ehRedeLocal("192.168.1.256"));
        assertFalse(RedeLocal.ehRedeLocal("192.168.1"));
        assertFalse(RedeLocal.ehRedeLocal(null));
    }
}
