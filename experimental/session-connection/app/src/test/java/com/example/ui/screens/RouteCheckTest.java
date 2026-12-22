package com.example.ui.screens;

import java.net.*;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class RouteCheckTest {
    @Test public void stableRouteAndFailures() {
        RouteCheck lan = new RouteCheck("lan","a",new int[]{12,11,13},"");
        RouteCheck vpn = new RouteCheck("tailnet","b",new int[]{8,8,8},"");
        RouteCheck partial = new RouteCheck("wireguard","c",new int[]{1,1},"timeout");
        RouteCheck failed = new RouteCheck("lan","d",new int[]{1},"timeout");
        assertEquals(12,lan.medianMs);
        assertEquals(1,lan.variationMs);
        assertSame(lan,RouteCheck.best(Arrays.asList(vpn,lan,partial),"lan"));
        assertSame(vpn,RouteCheck.best(Arrays.asList(lan,vpn,partial),"auto"));
        assertNull(RouteCheck.best(Arrays.asList(failed),"lan"));
    }
    @Test public void loopbackAndInvalidTarget() throws Exception {
        try (ServerSocket server = new ServerSocket(0,8,InetAddress.getByName("127.0.0.1"))) {
            assertEquals(3,RouteCheck.measure("lan","127.0.0.1",server.getLocalPort()).successes);
            assertEquals(3,RouteCheck.measure("lan","127.0.0.1:"+server.getLocalPort(),1).successes);
        }
        assertEquals(0,RouteCheck.measure("lan","bad/path",80).successes);
        assertEquals(0,RouteCheck.measure("lan","127.0.0.1",0).successes);
    }
}
