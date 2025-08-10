package com.example.mTLS_Server.service;

import org.apache.catalina.connector.Connector;
import org.apache.coyote.http11.AbstractHttp11JsseProtocol;
import org.springframework.boot.web.embedded.tomcat.TomcatWebServer;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.stereotype.Component;

@Component
public class SslReloader {

    private final ServletWebServerApplicationContext context;

    public SslReloader(ServletWebServerApplicationContext context) {
        this.context = context;
    }

    public void reloadSslContext() {
        System.out.println("[INFO] Reloading SSL context...");

        TomcatWebServer webServer = (TomcatWebServer) context.getWebServer();
        Connector connector = webServer.getTomcat().getConnector();

        if (connector.getProtocolHandler() instanceof AbstractHttp11JsseProtocol<?> protocol) {
            protocol.reloadSslHostConfigs();
            System.out.println("[INFO] SSL context reloaded successfully.");
        } else {
            System.out.println("[ERROR] Not a JSSE-based protocol handler.");
        }
    }
}

