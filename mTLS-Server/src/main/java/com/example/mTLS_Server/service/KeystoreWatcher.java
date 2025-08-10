package com.example.mTLS_Server.service;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.*;

@Component
public class KeystoreWatcher {

    private static final String KEYSTORE_PATH = "/Users/raghuveerrohine/spiffe-poc/svids-server/keystore.p12";
    private static final String TRUSTSTORE_PATH = "/Users/raghuveerrohine/spiffe-poc/svids-server/truststore.p12";

    @Autowired
    private SslReloader sslReloader;
    @PostConstruct
    public void watchFiles() {
        Thread watcherThread = new Thread(() -> {
            try {
                watch();
            } catch (IOException | InterruptedException e) {
                e.printStackTrace();
            }
        });
        watcherThread.setDaemon(true);
        watcherThread.start();
    }

    private void watch() throws IOException, InterruptedException {
        Path dir = Paths.get("/Users/raghuveerrohine/spiffe-poc/svids-server");
        WatchService watchService = FileSystems.getDefault().newWatchService();
        dir.register(watchService, StandardWatchEventKinds.ENTRY_MODIFY);

        while (true) {
            WatchKey key = watchService.take();
            boolean reload = false;

            for (WatchEvent<?> event : key.pollEvents()) {
                Path changed = (Path) event.context();
                if (changed.endsWith("keystore.p12") || changed.endsWith("truststore.p12")) {
                    System.out.println("[INFO] Detected keystore/truststore change: " + changed);
                    reload = true;
                }
            }

            if (reload) {
                sslReloader.reloadSslContext(); // Call your reload logic
            }

            key.reset();
        }
    }
}

