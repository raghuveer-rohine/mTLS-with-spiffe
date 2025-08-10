package com.example.config;

import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.core5.ssl.SSLContexts;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLPeerUnverifiedException;
import java.security.KeyStore;
import java.io.FileInputStream;
import java.security.cert.CertificateParsingException;
import java.security.cert.X509Certificate;
import java.util.Collection;
import java.util.List;

import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.ssl.SSLConnectionSocketFactoryBuilder;

@Configuration
public class Config {

    @Bean
    public RestTemplate restTemplate() throws Exception {
        char[] password = "client123".toCharArray();
        char[] passwordTrustStore = "trust123".toCharArray();

        // Load keystore.p12 from file system (not classpath)
        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        try (FileInputStream keyStoreStream = new FileInputStream("/Users/raghuveerrohine/spiffe-poc/svids-client/keystore.p12")) {
            keyStore.load(keyStoreStream, password);
        }

        // Load truststore.p12 from file system (not classpath)
        KeyStore trustStore = KeyStore.getInstance("PKCS12");
        try (FileInputStream trustStoreStream = new FileInputStream("/Users/raghuveerrohine/spiffe-poc/svids-client/truststore.p12")) {
            trustStore.load(trustStoreStream, passwordTrustStore);
        }

        // Verify that keystores are loaded properly
        System.out.println("KeyStore aliases count: " + keyStore.size());
        System.out.println("TrustStore aliases count: " + trustStore.size());

        // Custom SPIFFE HostnameVerifier
        HostnameVerifier spiffeVerifier = (hostname, session) -> {
            try {
                X509Certificate cert = (X509Certificate) session.getPeerCertificates()[0];
                Collection<List<?>> altNames = cert.getSubjectAlternativeNames();
                if (altNames != null) {
                    for (List<?> entry : altNames) {
                        Integer type = (Integer) entry.get(0);
                        if (type == 6) { // 6 = URI SAN
                            String spiffeId = (String) entry.get(1);
                            return "spiffe://example.org/java-server".equals(spiffeId);
                        }
                    }
                }
            } catch (SSLPeerUnverifiedException | CertificateParsingException e) {
                e.printStackTrace();
            }
            return false;
        };

        // Build SSLContext with both keystore and truststore
        SSLContext sslContext = SSLContexts.custom()
                .loadKeyMaterial(keyStore, password)
                .loadTrustMaterial(trustStore, null)
                .build();

        PoolingHttpClientConnectionManager connectionManager =
                PoolingHttpClientConnectionManagerBuilder.create()
                        .setSSLSocketFactory(
                                SSLConnectionSocketFactoryBuilder.create()
                                        .setSslContext(sslContext)
                                        .setHostnameVerifier(spiffeVerifier) // Disable hostname verification
                                        .build()
                        )
                        .build();

        CloseableHttpClient httpClient = HttpClients.custom()
                .setConnectionManager(connectionManager)
                .build();

        HttpComponentsClientHttpRequestFactory factory =
                new HttpComponentsClientHttpRequestFactory(httpClient);

        return new RestTemplate(factory);
    }
}