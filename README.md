# Yapper

A real-time desktop chat app in Java 21. A Swing client talks to a TCP server over TLS 1.3, using one JSON message per line. The server stores everything in MySQL.

You can register, chat in group rooms and in direct messages, and delete a chat. Messages arrive instantly, and the last 20 load when you open a room.

![Yapper chat window](docs/images/chat-dark.png)

**Modules:** `yapper-common` (the protocol, shared by both sides), `yapper-server`, `yapper-client`.

---

## Client

### Start it

You need **JDK 21**. No Maven install is needed: the repository has the Maven Wrapper.

```bash
git clone https://github.com/bvilii/yapper-tcp.git
cd yapper-tcp
./mvnw install -DskipTests
./mvnw -pl yapper-client exec:java -Dexec.mainClass=io.github.bvilii.yapper.client.Main
```

On Windows, use `mvnw.cmd` instead of `./mvnw`. You can also open the project in IntelliJ IDEA and run `io.github.bvilii.yapper.client.Main`.

Without any settings, the client connects to the public Yapper server and trusts only its certificate.

### Use it

- Register, or log in.
- **+ Room** creates a group room, **+ DM** starts a direct message.
- Type a message and press **Enter**.
- Right-click a room and choose **Delete** to remove it for everyone.
- **View → Theme** switches between light and dark.

### Environment variables (all optional)

| Variable | Default | Description |
| --- | --- | --- |
| `CHAT_HOST` | `bvilii-yapper.duckdns.org` | Server host name. It must match the server certificate. |
| `CHAT_PORT` | `9099` | Server port |
| `CHAT_SERVER_CERT` | the built-in certificate | Path of your own server's certificate |

To use your own server, set them before you start the client (for example in the IntelliJ run configuration):

```
CHAT_HOST=localhost
CHAT_PORT=9099
CHAT_SERVER_CERT=/path/to/server.crt
```

### Classes

<!-- Blueprint class diagram of the client -->
![Client class diagram](docs/images/client-classes.png)

The UI (`frontend`) talks only to the services. The services keep the client state and notify the UI through observer interfaces.

---

## Server

The server and MySQL run with Docker Compose. You need **Docker** with Docker Compose.

### Environment variables (`.env`)

Copy `.env.example` to `.env` and fill it in. Docker Compose reads it automatically.

| Variable | Required | Description |
| --- | --- | --- |
| `MYSQL_ROOT_PASSWORD` | yes | Password of MySQL's root user |
| `MYSQL_DATABASE` | yes | Database created on the first start, e.g. `yapper` |
| `YAPPER_DB_USER` | yes | Database user the server logs in with (MySQL creates it) |
| `YAPPER_DB_PASSWORD` | yes | Password of that user |
| `YAPPER_DB_URL` | yes | JDBC URL, with Compose: `jdbc:mysql://mysql:3306/yapper` |
| `YAPPER_KEYSTORE_FILE` | yes | Path of `server.p12` on your machine; Compose mounts it into the container |
| `YAPPER_KEYSTORE_PASSWORD` | yes | Password of the keystore |
| `YAPPER_SERVER_PORT` | no | Port the server listens on, default `9099` |

If a required variable is missing, the server stops at startup and says which one.

### Run your own server

**1. Create a TLS keystore and certificate.** Keep them outside the repository.

```bash
keytool -genkeypair -alias yapper -keyalg RSA -keysize 2048 -validity 825 \
  -storetype PKCS12 -keystore server.p12 \
  -dname "CN=localhost" -ext "SAN=dns:localhost,ip:127.0.0.1"
keytool -exportcert -alias yapper -keystore server.p12 -rfc -file server.crt
```

The client checks the host name, so `SAN` must contain the name clients connect to. For a public server, use its domain, e.g. `-ext "SAN=dns:chat.example.com"`.

**2. Fill in `.env`.**

```bash
cp .env.example .env
```

Set `YAPPER_KEYSTORE_FILE` to the path of your `server.p12`.

**3. Start MySQL and the server.**

```bash
docker compose up -d --build
docker compose ps
```

On the first start, MySQL creates the tables from `db/schema.sql`. The server waits for MySQL, then listens on port **9099**.

**4. Connect a client.** Give it your `server.crt`, as described in the client's [environment variables](#environment-variables-all-optional).

### Classes

<!-- Blueprint class diagram of the server -->
![Server class diagram](docs/images/server-classes.png)

The server has four layers: **network → controller → service → persistence**. The controller routes each message to a service; the services hold the business rules and use the repositories for the database.

---

## Threads

**Server:** every thread per client is a virtual thread, so a blocking read per client is cheap.
<!-- Blueprint thread diagram -->
![Threads](docs/images/server-threads.png)

- The **accept loop** waits for connections and starts a handler for each client.
- Each client gets a **reader** thread. It reads one JSON line at a time and handles it.
- Each client also gets a **writer** thread, started by the reader thread. It takes lines from a `BlockingQueue` and writes them to the socket. Sending only puts a line on the queue, so a slow client never holds up the others.
- When a connection ends, for whatever reason, one idempotent `disconnect()` closes the socket, stops the writer and removes the user from the online list.


**Client:**
<!-- Blueprint thread diagram -->
![Threads](docs/images/client-threads.png)

- A **reader** thread reads the server's messages and updates the client state.
- A **writer** thread sends the user's messages, so the UI never waits for the network.
- Every UI change runs on the Swing **Event Dispatch Thread** (`SwingUtilities.invokeLater`).
