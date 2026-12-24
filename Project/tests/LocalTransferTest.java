package io.nodi.browser;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;

public class LocalTransferTest {
    public static void main(String[] args) throws Exception {
        byte[] data = new byte[8 * 1024 * 1024];
        for (int i = 0; i < data.length; i++) data[i] = (byte)i;
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try {
                boolean drop = exchange.getRequestURI().getPath().equals("/drop");
                boolean resume = drop && "bytes=2097152-".equals(exchange.getRequestHeaders().getFirst("Range"))
                    && "\"sample\"".equals(exchange.getRequestHeaders().getFirst("If-Range"));
                int start = resume ? data.length / 4 : 0;
                exchange.getResponseHeaders().set("Connection", "close");
                exchange.getResponseHeaders().set("ETag", "\"sample\"");
                if (resume) exchange.getResponseHeaders().set("Content-Range", "bytes " + start + "-8388607/8388608");
                exchange.sendResponseHeaders(resume ? 206 : 200, data.length - start);
                exchange.getResponseBody().write(data, start, drop && !resume ? data.length / 4 : data.length - start);
            } finally {
                exchange.close();
            }
        });
        server.start();
        try {
            Check.main(new String[]{"http://127.0.0.1:" + server.getAddress().getPort()});
        } finally {
            server.stop(0);
        }
    }
}
