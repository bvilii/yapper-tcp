package io.github.bvilii.yapper.server.network.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;

public class ClientConnection {
    private static final Logger log = LoggerFactory.getLogger(ClientConnection.class);

    private final Socket socket;
    private final BufferedWriter bw;
    private final BufferedReader br;
    private SocketWriter writer;
    private Future<?> writerTask;

    public ClientConnection(Socket socket, BufferedWriter bw, BufferedReader br){
        this.socket = socket;
        this.bw = bw;
        this.br = br;
    }

    public static ClientConnection open(Socket socket) throws IOException {
        BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
        BufferedReader br = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

        return new ClientConnection(socket, bw, br);
    }

    public void startWriter(ExecutorService executor, Runnable onClientError) {
        writer = new SocketWriter(bw, onClientError);
        writerTask = executor.submit(writer);
    }

    public void writeToClient(String message){
        writer.addToQueue(message);
    }

    public String getMessageFromClient() throws IOException {
        return br.readLine();
    }

    public void close() {
        try {
            socket.close();
        } catch (IOException e) {
            log.warn("Error while closing a socket", e);
        }
        if (writerTask != null) {
            writerTask.cancel(true);
        }
    }
}
