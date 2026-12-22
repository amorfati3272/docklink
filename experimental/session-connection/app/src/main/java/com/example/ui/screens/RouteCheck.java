package com.example.ui.screens;

import java.net.*;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

public final class RouteCheck {
    public final String route;
    public final String endpoint;
    public final int successes, medianMs, variationMs;
    public final String error;

    RouteCheck(String route, String endpoint, int[] times, String error) {
        this.route = route;
        this.endpoint = endpoint;
        this.error = error;
        successes = times.length;
        int delta = 0;
        for (int i = 1; i < successes; i++) delta += Math.abs(times[i] - times[i-1]);
        variationMs = successes < 2 ? 0 : delta / (successes-1);
        Arrays.sort(times);
        medianMs = successes == 0 ? 0 : (int)(((long) times[(successes-1)/2] + times[successes/2])/2);
    }

    // Only the user's configured service. No discovery, payload or authentication.
    public static RouteCheck measure(String route, String endpoint, int defaultPort) throws InterruptedException {
        int[] times = new int[3];
        int count = 0;
        String error = "";
        try {
            String value = endpoint.trim();
            if (value.indexOf(':') != value.lastIndexOf(':') && !value.startsWith("[")) value = "[" + value + "]";
            URI uri = new URI("tcp://" + value);
            if (uri.getHost() == null || uri.getUserInfo() != null || uri.getQuery() != null ||
                uri.getFragment() != null || !uri.getPath().isEmpty()) throw new IllegalArgumentException();
            int port = uri.getPort() == -1 ? defaultPort : uri.getPort();
            if (port < 1 || port > 65535) throw new IllegalArgumentException();
            InetSocketAddress target = new InetSocketAddress(uri.getHost(), port);
            if (target.isUnresolved()) throw new UnknownHostException();
            for (int i = 0; i < times.length; i++) {
                if (Thread.interrupted()) throw new InterruptedException();
                if (i > 0) Thread.sleep(120);
                try (Socket socket = new Socket()) {
                    long start = System.nanoTime();
                    socket.connect(target, 1200);
                    times[count++] = (int)((System.nanoTime()-start)/1000000L);
                } catch (SocketTimeoutException ex) { error = "Timeout • check route or firewall"; }
                  catch (ConnectException ex) { error = "Connect failed • check service and port"; }
                  catch (IOException ex) { error = "Network error • check network or VPN"; }
            }
        } catch (UnknownHostException ex) { error = "Address lookup failed"; }
          catch (IllegalArgumentException | URISyntaxException ex) { error = "Invalid host or port"; }
          catch (SecurityException ex) { error = "Network access denied"; }
        return new RouteCheck(route, endpoint, Arrays.copyOf(times,count),error);
    }

    public static RouteCheck best(List<RouteCheck> results, String current) {
        RouteCheck winner = null;
        for (RouteCheck r : results) {
            if (r.successes < 2) continue;
            if (winner == null || r.successes > winner.successes ||
                (r.successes == winner.successes && r.score(current) < winner.score(current))) winner = r;
        }
        return winner;
    }

    private int score(String current) {
        return medianMs + variationMs + (route.equals(current) ? 0 : 8);
    }
}
