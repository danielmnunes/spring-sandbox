package br.com.sandbox.resilience;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class SlowBodyTest {
    @Test
    void timeoutCancelsPendingBodyRead() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var closed = new CountDownLatch(1);
        server.createContext("/", exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(200, 0);
                exchange.getResponseBody().write('a');
                exchange.getResponseBody().flush();
                while (true) {
                    Thread.sleep(50);
                    exchange.getResponseBody().write(new byte[8192]);
                    exchange.getResponseBody().flush();
                }
            } catch (java.io.IOException e) {
                closed.countDown();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        server.start();
        var metrics = new SimpleMeterRegistry();
        try {
            var client = new ResilientClient(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/"),
                    200, 1, 0, 250, metrics);
            assertThrows(ResilientClient.Unavailable.class, client::get);
            assertTrue(closed.await(3, TimeUnit.SECONDS), "o servidor deve observar o fechamento da conexão");
        } finally {
            metrics.close();
            server.stop(0);
        }
    }

    @Test
    void timeoutCoversBodyAndReleasesHalfOpenProbe() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var executor = Executors.newCachedThreadPool();
        var calls = new AtomicInteger();
        var slow = new AtomicBoolean(true);
        server.setExecutor(executor);
        server.createContext("/", exchange -> {
            calls.incrementAndGet();
            try (exchange) {
                exchange.sendResponseHeaders(200, 2);
                exchange.getResponseBody().write('a');
                exchange.getResponseBody().flush();
                if (slow.get()) Thread.sleep(3000);
                exchange.getResponseBody().write('b');
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (java.io.IOException ignored) {
                // O cliente pode cancelar a leitura antes do segundo byte.
            }
        });
        server.start();
        var metrics = new SimpleMeterRegistry();
        try {
            var client = new ResilientClient(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/"),
                    200, 3, 0, 250, metrics);
            assertTimeoutPreemptively(Duration.ofSeconds(4), () -> {
                assertThrows(ResilientClient.Unavailable.class, client::get);
                assertEquals(3, calls.get());
                assertThrows(ResilientClient.Unavailable.class, client::get);
                assertEquals(6, calls.get());
                assertEquals(1.0, metrics.get("lab.circuit.state").tag("state", "OPEN").gauge().value());
                assertThrows(ResilientClient.Unavailable.class, client::get);
                assertEquals(6, calls.get());
                Thread.sleep(300);
                assertThrows(ResilientClient.Unavailable.class, client::get);
                assertEquals(9, calls.get());
                assertEquals(1.0, metrics.get("lab.circuit.state").tag("state", "OPEN").gauge().value());
                slow.set(false);
                Thread.sleep(300);
                assertEquals("ab", client.get());
                assertEquals(10, calls.get());
                assertEquals(1.0, metrics.get("lab.circuit.state").tag("state", "CLOSED").gauge().value());
            });
        } finally {
            metrics.close();
            server.stop(0);
            executor.shutdownNow();
        }
    }
}
