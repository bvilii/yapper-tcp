package io.github.bvilii.yapper.server.network.client;

import java.io.BufferedWriter;
import java.io.IOException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

public class SocketWriter implements Runnable {
    private final BlockingQueue<String> messageQueue;
    private final BufferedWriter bw;
    private final Runnable onClientError;

    public SocketWriter(BufferedWriter bw, Runnable onClientError) {
        this.onClientError = onClientError;
        messageQueue = new LinkedBlockingQueue<>();
        this.bw = bw;
    }

    @Override
    public void run() {
        try {
            while (true) {
                sendToClient(messageQueue.take());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            onClientError.run();
        }
    }

    private void sendToClient(String message) throws IOException {
        bw.write(message);
        bw.write('\n');
        bw.flush();
    }

    public void addToQueue(String message){
        messageQueue.add(message);
    }
}
