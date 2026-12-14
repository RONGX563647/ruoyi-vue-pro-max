package cn.iocoder.yudao.framework.cache.jmeter;

import cn.iocoder.yudao.framework.cache.core.caffeine.CaffeineLocalCacheFactory;
import cn.iocoder.yudao.framework.cache.core.guava.GuavaLocalCacheFactory;
import cn.iocoder.yudao.framework.cache.core.jetcache.JetCacheLocalCacheFactory;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCache;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheFactory;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheOptions;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * 供 JMeter 压测使用的本地缓存 HTTP 服务。
 *
 * <p>用法：{@code java ... LocalCacheBenchmarkServer <port> <provider> <keyCount>}</p>
 * <p>接口：</p>
 * <ul>
 *     <li>GET /get?key=k：读取缓存（未命中触发加载）</li>
 *     <li>GET /getIfPresent?key=k：只读取缓存</li>
 *     <li>GET /put?key=k&value=v：写入缓存</li>
 *     <li>GET /invalidate?key=k：失效单个 key</li>
 *     <li>GET /invalidateAll：失效全部</li>
 *     <li>GET /health：健康检查</li>
 * </ul>
 *
 * @author 芋道源码
 */
public class LocalCacheBenchmarkServer {

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 18080;
        String provider = args.length > 1 ? args[1] : "guava";
        int keyCount = args.length > 2 ? Integer.parseInt(args[2]) : 1000;

        LocalCacheFactory factory = createFactory(provider);
        LocalCache<String, String> cache = factory.create(LocalCacheOptions.builder()
                        .maximumSize(Math.max(100, keyCount))
                        .build(),
                key -> "loaded-" + key);
        // 预热：让压测聚焦在缓存命中路径
        for (int i = 0; i < keyCount; i++) {
            cache.get(String.valueOf(i));
        }

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.setExecutor(Executors.newFixedThreadPool(128));
        server.createContext("/get", exchange -> handleGet(exchange, cache));
        server.createContext("/getIfPresent", exchange -> handleGetIfPresent(exchange, cache));
        server.createContext("/put", exchange -> handlePut(exchange, cache));
        server.createContext("/invalidate", exchange -> handleInvalidate(exchange, cache));
        server.createContext("/invalidateAll", exchange -> handleInvalidateAll(exchange, cache));
        server.createContext("/health", exchange -> respond(exchange, 200, "ok"));
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop(0);
            cache.close();
        }));
        server.start();
        System.out.println("READY provider=" + provider + " port=" + port + " keys=" + keyCount);
        System.out.flush();
        Thread.currentThread().join();
    }

    private static LocalCacheFactory createFactory(String provider) {
        if ("guava".equalsIgnoreCase(provider)) {
            return new GuavaLocalCacheFactory();
        }
        if ("caffeine".equalsIgnoreCase(provider)) {
            return new CaffeineLocalCacheFactory();
        }
        if ("jetcache".equalsIgnoreCase(provider)) {
            return new JetCacheLocalCacheFactory();
        }
        throw new IllegalArgumentException("未知 provider：" + provider);
    }

    private static void handleGet(HttpExchange exchange, LocalCache<String, String> cache) throws IOException {
        try {
            String key = requiredQuery(exchange, "key");
            respond(exchange, 200, cache.get(key));
        } catch (Throwable ex) {
            respond(exchange, 500, "error: " + ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
    }

    private static void handleGetIfPresent(HttpExchange exchange, LocalCache<String, String> cache) throws IOException {
        try {
            String key = requiredQuery(exchange, "key");
            String value = cache.getIfPresent(key);
            respond(exchange, 200, value != null ? value : "");
        } catch (Throwable ex) {
            respond(exchange, 500, "error: " + ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
    }

    private static void handlePut(HttpExchange exchange, LocalCache<String, String> cache) throws IOException {
        try {
            String key = requiredQuery(exchange, "key");
            String value = requiredQuery(exchange, "value");
            cache.put(key, value);
            respond(exchange, 200, "ok");
        } catch (Throwable ex) {
            respond(exchange, 500, "error: " + ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
    }

    private static void handleInvalidate(HttpExchange exchange, LocalCache<String, String> cache) throws IOException {
        try {
            String key = requiredQuery(exchange, "key");
            cache.invalidate(key);
            respond(exchange, 200, "ok");
        } catch (Throwable ex) {
            respond(exchange, 500, "error: " + ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
    }

    private static void handleInvalidateAll(HttpExchange exchange, LocalCache<String, String> cache) throws IOException {
        try {
            cache.invalidateAll();
            respond(exchange, 200, "ok");
        } catch (Throwable ex) {
            respond(exchange, 500, "error: " + ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
    }

    private static String requiredQuery(HttpExchange exchange, String name) {
        String value = parseQuery(exchange.getRequestURI().getRawQuery()).get(name);
        if (value == null) {
            throw new IllegalArgumentException("缺少参数：" + name);
        }
        return value;
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> result = new HashMap<>();
        if (rawQuery == null || rawQuery.isEmpty()) {
            return result;
        }
        for (String pair : rawQuery.split("&")) {
            int index = pair.indexOf('=');
            try {
                if (index >= 0) {
                    result.put(URLDecoder.decode(pair.substring(0, index), "UTF-8"),
                            URLDecoder.decode(pair.substring(index + 1), "UTF-8"));
                } else {
                    result.put(URLDecoder.decode(pair, "UTF-8"), "");
                }
            } catch (Exception ex) {
                throw new IllegalArgumentException("非法查询参数：" + pair, ex);
            }
        }
        return result;
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

}
