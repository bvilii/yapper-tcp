package io.github.bvilii.yapper.server.controller;

import io.github.bvilii.yapper.server.network.client.ClientConnection;
import io.github.bvilii.yapper.server.persistence.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;

public class ClientHandler implements Runnable {
    private static final Logger log = LoggerFactory.getLogger(ClientHandler.class);

    private final ExecutorService executor;
    private final ClientConnection connection;
    private final MessageController router;
    private volatile User user;
    private final AtomicBoolean disconnected = new AtomicBoolean(false);

    public ClientHandler(ExecutorService executor, ClientConnection connection, MessageController router) {
        this.executor = executor;
        this.connection = connection;
        this.router = router;
    }

    @Override
    public void run() {
        connection.startWriter(executor, this::disconnect);
        try {
            readLoop();
        } catch (IOException e) {
            log.debug("Connection lost", e);
        } finally {
            disconnect();
        }
    }

    private void readLoop() throws IOException {
        String line;
        while ((line = connection.getMessageFromClient()) != null) {
            try {
                router.handleMessage(line, this);
            } catch (RuntimeException e) {
                log.error("Failed to handle a message", e);
            }
        }
    }


    public void send(String message) {
        if (disconnected.get()) {
            return;
        }
        connection.writeToClient(message);
    }

    public boolean isAuthenticated() {
        return user != null;
    }

    public void authenticate(User user) {
        this.user = user;
    }

    public User getUser() {
        return user;
    }

    public void logout() {
        user = null;
    }

    public void disconnect() {
        if (!disconnected.compareAndSet(false, true)) {
            return;
        }

        connection.close();
        router.clientDisconnected(this);
        User current = user;
        log.info("Client disconnected: {}", current != null ? current.username() : "not logged in");
    }
}
