package com.mathabo.jointfund.web;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;

import com.mathabo.jointfund.service.FundService;
import com.sun.net.httpserver.HttpServer;

public final class WebServer {
    private final HttpServer server;

    public WebServer(FundService fundService) throws IOException {
        InetSocketAddress address = new InetSocketAddress(InetAddress.getLoopbackAddress(), 8080);
        server = HttpServer.create(address, 0);
        server.createContext("/", new RequestHandler(fundService));
    }

    public void start() {
        server.start();
        System.out.println("JointFund is running at http://localhost:8080");
    }
}
