package ChronoClash.current;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

public final class AccountServer {
    private static final int PASSWORD_ITERATIONS = 210_000;
    private static final int MAX_REQUEST_BYTES = 16_384;
    private static final int DECK_SLOT_COUNT = 5;
    private static final long SESSION_LIFETIME_MILLIS = 12L * 60 * 60 * 1000;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final List<String> CARD_NAMES = cardNames();
    private static volatile HttpServer embeddedServer;

    private final Path dataFile;
    private final Map<String, Account> accounts = new HashMap<>();
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    private AccountServer(Path dataFile) throws IOException {
        this.dataFile = dataFile.toAbsolutePath();
        loadAccounts();
    }

    static synchronized void ensureLocalServer(int port) throws IOException {
        if (embeddedServer != null) return;
        URL healthUrl = URI.create("http://127.0.0.1:" + port + "/health").toURL();
        HttpURLConnection connection = (HttpURLConnection) healthUrl.openConnection();
        connection.setConnectTimeout(300);
        connection.setReadTimeout(300);
        try {
            int status = connection.getResponseCode();
            if (status == 200) {
                try (java.io.InputStream input = connection.getInputStream()) {
                    if ("ok".equals(new String(input.readAllBytes(), StandardCharsets.UTF_8))) return;
                }
            }
            throw new IOException("Port " + port + " is already in use by a service that is not ChronoClash.");
        } catch (ConnectException e) {
            Path dataFile = Paths.get(System.getProperty("user.home"), ".chronoclash", "accounts.properties");
            AccountServer service = new AccountServer(dataFile);
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 64);
            server.createContext("/", service::handle);
            server.setExecutor(Executors.newFixedThreadPool(
                Math.max(4, Runtime.getRuntime().availableProcessors()), task -> {
                    Thread thread = new Thread(task, "chronoclash-local-account");
                    thread.setDaemon(true);
                    return thread;
                }));
            server.start();
            embeddedServer = server;
            System.out.println("Started local ChronoClash account service on 127.0.0.1:" + port);
            System.out.println("Account data: " + service.dataFile);
        } finally {
            connection.disconnect();
        }
    }

    public static void main(String[] args) throws Exception {
        String host = "127.0.0.1";
        int port = 8080;
        Path dataFile = Paths.get("chronoclash-accounts.properties");
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--host":
                    host = requireArgument(args, ++i, "--host");
                    break;
                case "--port":
                    port = Integer.parseInt(requireArgument(args, ++i, "--port"));
                    break;
                case "--data":
                    dataFile = Paths.get(requireArgument(args, ++i, "--data"));
                    break;
                default:
                    throw new IllegalArgumentException("Unknown option: " + args[i]);
            }
        }
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Port must be from 1 to 65535.");

        AccountServer service = new AccountServer(dataFile);
        HttpServer server = HttpServer.create(new InetSocketAddress(host, port), 64);
        server.createContext("/", service::handle);
        server.setExecutor(Executors.newFixedThreadPool(Math.max(4, Runtime.getRuntime().availableProcessors())));
        server.start();
        System.out.println("ChronoClash account API listening on " + host + ":" + port);
        System.out.println("Account data: " + service.dataFile);
    }

    private static String requireArgument(String[] args, int index, String option) {
        if (index >= args.length) throw new IllegalArgumentException("Missing value for " + option);
        return args[index];
    }

    private void handle(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            if (path.equals("/health") && exchange.getRequestMethod().equals("GET")) {
                send(exchange, 200, "ok");
                return;
            }
            if (!path.startsWith("/api/")) {
                send(exchange, 404, "Not found.");
                return;
            }
            if (!exchange.getRequestMethod().equals("POST")) {
                send(exchange, 405, "POST required.");
                return;
            }

            Map<String, String> form = parseForm(readBody(exchange));
            switch (path) {
                case "/api/register":
                    register(exchange, form);
                    break;
                case "/api/login":
                    login(exchange, form);
                    break;
                case "/api/logout":
                    sessions.remove(bearerToken(exchange));
                    send(exchange, 200, "ok");
                    break;
                case "/api/profile":
                    profile(exchange);
                    break;
                case "/api/deck":
                    saveDeck(exchange, form);
                    break;
                case "/api/deck-slot":
                    saveDeckSlot(exchange, form);
                    break;
                case "/api/result":
                    recordResult(exchange, form);
                    break;
                case "/api/story-progress":
                    saveStoryProgress(exchange, form);
                    break;
                default:
                    send(exchange, 404, "Not found.");
            }
        } catch (BadRequest e) {
            send(exchange, 400, e.getMessage());
        } catch (Unauthorized e) {
            send(exchange, 401, e.getMessage());
        } catch (IOException e) {
            System.err.println("Account service I/O error: " + e.getMessage());
            send(exchange, 500, "Could not save account data.");
        } finally {
            exchange.close();
        }
    }

    private synchronized void register(HttpExchange exchange, Map<String, String> form) throws IOException {
        String username = username(form.get("username"));
        char[] password = password(form.get("password"));
        if (accounts.containsKey(username.toLowerCase(java.util.Locale.ROOT))) {
            throw new BadRequest("That username is already taken.");
        }
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        List<String> deck = defaultDeck();
        Account account = new Account(username, salt, hashPassword(password, salt), 0, 0,
            1, deck, initialDeckSlots(deck));
        accounts.put(username.toLowerCase(java.util.Locale.ROOT), account);
        try {
            persistAccounts();
        } catch (IOException e) {
            accounts.remove(username.toLowerCase(java.util.Locale.ROOT));
            throw e;
        } finally {
            java.util.Arrays.fill(password, '\0');
        }
        createSession(exchange, username);
    }

    private synchronized void login(HttpExchange exchange, Map<String, String> form) throws IOException {
        String username = username(form.get("username"));
        char[] password = password(form.get("password"));
        try {
            Account account = accounts.get(username.toLowerCase(java.util.Locale.ROOT));
            byte[] candidate = hashPassword(password, account == null ? new byte[16] : account.salt);
            if (account == null || !MessageDigest.isEqual(candidate, account.passwordHash)) {
                throw new Unauthorized("Incorrect username or password.");
            }
            createSession(exchange, account.username);
        } finally {
            java.util.Arrays.fill(password, '\0');
        }
    }

    private void createSession(HttpExchange exchange, String username) throws IOException {
        byte[] tokenBytes = new byte[32];
        RANDOM.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        sessions.put(token, new Session(username, System.currentTimeMillis() + SESSION_LIFETIME_MILLIS));
        send(exchange, 200, token);
    }

    private synchronized void profile(HttpExchange exchange) throws IOException {
        Account account = authenticatedAccount(exchange);
        Properties result = new Properties();
        result.setProperty("username", account.username);
        result.setProperty("wins", Integer.toString(account.wins));
        result.setProperty("losses", Integer.toString(account.losses));
        result.setProperty(
            "storyUnlockedChapter", Integer.toString(account.storyUnlockedChapter));
        result.setProperty("deck", String.join(",", account.deck));
        for (int i = 0; i < DECK_SLOT_COUNT; i++) {
            result.setProperty("deckSlot" + (i + 1), String.join(",", account.deckSlots.get(i)));
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        result.store(output, null);
        send(exchange, 200, output.toString(StandardCharsets.UTF_8));
    }

    private synchronized void saveDeck(HttpExchange exchange, Map<String, String> form) throws IOException {
        Account account = authenticatedAccount(exchange);
        List<String> deck = parseDeck(form.get("cards"));
        List<String> previous = account.deck;
        account.deck = deck;
        try {
            persistAccounts();
        } catch (IOException e) {
            account.deck = previous;
            throw e;
        }
        send(exchange, 200, "ok");
    }

    private synchronized void saveStoryProgress(
            HttpExchange exchange, Map<String, String> form) throws IOException {
        Account account = authenticatedAccount(exchange);
        int unlockedChapter;
        try {
            unlockedChapter = Integer.parseInt(form.get("unlockedChapter"));
        } catch (RuntimeException e) {
            throw new BadRequest("Unlocked story chapter must be a number from 1 to 16.");
        }
        if (unlockedChapter < 1 || unlockedChapter > 16) {
            throw new BadRequest("Unlocked story chapter must be from 1 to 16.");
        }
        int previous = account.storyUnlockedChapter;
        account.storyUnlockedChapter = Math.max(previous, unlockedChapter);
        try {
            if (account.storyUnlockedChapter != previous) persistAccounts();
        } catch (IOException e) {
            account.storyUnlockedChapter = previous;
            throw e;
        }
        send(exchange, 200, "ok");
    }

    private synchronized void saveDeckSlot(HttpExchange exchange, Map<String, String> form) throws IOException {
        Account account = authenticatedAccount(exchange);
        int slot;
        try {
            slot = Integer.parseInt(form.get("slot"));
        } catch (RuntimeException e) {
            throw new BadRequest("Deck slot must be a number from 1 to " + DECK_SLOT_COUNT + ".");
        }
        if (slot < 1 || slot > DECK_SLOT_COUNT) {
            throw new BadRequest("Deck slot must be a number from 1 to " + DECK_SLOT_COUNT + ".");
        }
        List<String> deck = parseDeck(form.get("cards"));
        List<String> previous = account.deckSlots.set(slot - 1, deck);
        try {
            persistAccounts();
        } catch (IOException e) {
            account.deckSlots.set(slot - 1, previous);
            throw e;
        }
        send(exchange, 200, "ok");
    }

    private synchronized void recordResult(HttpExchange exchange, Map<String, String> form) throws IOException {
        Account account = authenticatedAccount(exchange);
        String result = form.get("result");
        if (!"win".equals(result) && !"loss".equals(result)) {
            throw new BadRequest("Result must be win or loss.");
        }
        if ("win".equals(result)) account.wins++;
        else account.losses++;
        try {
            persistAccounts();
        } catch (IOException e) {
            if ("win".equals(result)) account.wins--;
            else account.losses--;
            throw e;
        }
        send(exchange, 200, "ok");
    }

    private synchronized Account authenticatedAccount(HttpExchange exchange) {
        String token = bearerToken(exchange);
        Session session = sessions.get(token);
        if (session == null) throw new Unauthorized("Sign in again to continue.");
        if (session.expiresAt < System.currentTimeMillis()) {
            sessions.remove(token);
            throw new Unauthorized("Your session expired. Sign in again.");
        }
        Account account = accounts.get(session.username.toLowerCase(java.util.Locale.ROOT));
        if (account == null) throw new Unauthorized("Sign in again to continue.");
        return account;
    }

    private static String bearerToken(HttpExchange exchange) {
        String authorization = exchange.getRequestHeaders().getFirst("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new Unauthorized("Sign in to continue.");
        }
        return authorization.substring(7);
    }

    private static String username(String value) {
        if (value == null || !value.matches("[A-Za-z0-9_]{3,20}")) {
            throw new BadRequest("Username must be 3-20 letters, numbers, or underscores.");
        }
        return value;
    }

    private static char[] password(String value) {
        if (value == null || value.length() < 10 || value.length() > 128) {
            throw new BadRequest("Password must be 10-128 characters.");
        }
        return value.toCharArray();
    }

    private static List<String> parseDeck(String raw) {
        if (raw == null) throw new BadRequest("A 40-card deck is required.");
        String[] cards = raw.split(",", -1);
        if (cards.length != 40) throw new BadRequest("Deck must contain exactly 40 cards.");
        Map<String, Integer> counts = new HashMap<>();
        for (String card : cards) {
            if (!CARD_NAMES.contains(card)) throw new BadRequest("Deck contains an unknown card.");
            int count = counts.merge(card, 1, Integer::sum);
            if (count > 4) throw new BadRequest("Decks may contain at most 4 copies of each card.");
        }
        return new ArrayList<>(java.util.Arrays.asList(cards));
    }

    private static Map<String, String> parseForm(String raw) {
        Map<String, String> values = new HashMap<>();
        try {
            for (String pair : raw.split("&")) {
                int split = pair.indexOf('=');
                String key = split < 0 ? pair : pair.substring(0, split);
                String value = split < 0 ? "" : pair.substring(split + 1);
                values.put(URLDecoder.decode(key, StandardCharsets.UTF_8),
                    URLDecoder.decode(value, StandardCharsets.UTF_8));
            }
        } catch (IllegalArgumentException e) {
            throw new BadRequest("Invalid form encoding.");
        }
        return values;
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        int total = 0;
        int read;
        while ((read = exchange.getRequestBody().read(buffer)) != -1) {
            total += read;
            if (total > MAX_REQUEST_BYTES) throw new BadRequest("Request is too large.");
            output.write(buffer, 0, read);
        }
        return output.toString(StandardCharsets.UTF_8);
    }

    private static void send(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    private static byte[] hashPassword(char[] password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, PASSWORD_ITERATIONS, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Password hashing is unavailable.", e);
        } finally {
            spec.clearPassword();
        }
    }

    private void loadAccounts() throws IOException {
        if (!Files.exists(dataFile)) return;
        Properties properties = new Properties();
        try (java.io.Reader reader = Files.newBufferedReader(dataFile, StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        Set<String> ids = new HashSet<>();
        for (String key : properties.stringPropertyNames()) {
            int separator = key.indexOf('.');
            if (separator <= 0) continue;
            String id = key.substring(0, separator);
            if (!ids.add(id)) continue;
            try {
                String prefix = id + ".";
                String name = new String(Base64.getUrlDecoder().decode(id), StandardCharsets.UTF_8);
                byte[] salt = Base64.getDecoder().decode(properties.getProperty(prefix + "salt"));
                byte[] hash = Base64.getDecoder().decode(properties.getProperty(prefix + "hash"));
                int wins = Integer.parseInt(properties.getProperty(prefix + "wins", "0"));
                int losses = Integer.parseInt(properties.getProperty(prefix + "losses", "0"));
                int storyUnlockedChapter =
                    Integer.parseInt(properties.getProperty(prefix + "storyUnlockedChapter", "1"));
                if (storyUnlockedChapter < 1 || storyUnlockedChapter > 16) {
                    throw new IllegalArgumentException("Invalid story progress.");
                }
                List<String> deck = parseDeck(properties.getProperty(prefix + "deck"));
                List<List<String>> deckSlots = new ArrayList<>();
                for (int slot = 1; slot <= DECK_SLOT_COUNT; slot++) {
                    String savedSlot = properties.getProperty(prefix + "deckSlot" + slot);
                    if (savedSlot == null && slot == 1) deckSlots.add(new ArrayList<>(deck));
                    else if (savedSlot == null || savedSlot.isEmpty()) deckSlots.add(new ArrayList<>());
                    else deckSlots.add(parseDeck(savedSlot));
                }
                accounts.put(name.toLowerCase(java.util.Locale.ROOT),
                    new Account(
                        name, salt, hash, wins, losses, storyUnlockedChapter, deck, deckSlots));
            } catch (RuntimeException e) {
                throw new IOException("Invalid account data entry: " + id, e);
            }
        }
    }

    private void persistAccounts() throws IOException {
        Properties properties = new Properties();
        for (Account account : accounts.values()) {
            String id = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(account.username.getBytes(StandardCharsets.UTF_8));
            String prefix = id + ".";
            properties.setProperty(prefix + "salt", Base64.getEncoder().encodeToString(account.salt));
            properties.setProperty(prefix + "hash", Base64.getEncoder().encodeToString(account.passwordHash));
            properties.setProperty(prefix + "wins", Integer.toString(account.wins));
            properties.setProperty(prefix + "losses", Integer.toString(account.losses));
            properties.setProperty(
                prefix + "storyUnlockedChapter", Integer.toString(account.storyUnlockedChapter));
            properties.setProperty(prefix + "deck", String.join(",", account.deck));
            for (int i = 0; i < DECK_SLOT_COUNT; i++) {
                properties.setProperty(prefix + "deckSlot" + (i + 1), String.join(",", account.deckSlots.get(i)));
            }
        }
        Path parent = dataFile.getParent();
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, "chronoclash-accounts-", ".tmp");
        try {
            try {
                Files.setPosixFilePermissions(temporary, Set.of(
                    PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
            } catch (UnsupportedOperationException ignored) {
                // The data file remains protected by the hosting operating system's defaults.
            }
            try (java.io.Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                properties.store(writer, "ChronoClash account data");
            }
            try {
                Files.move(temporary, dataFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, dataFile, StandardCopyOption.REPLACE_EXISTING);
            }
            try {
                Files.setPosixFilePermissions(dataFile, Set.of(
                    PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
            } catch (UnsupportedOperationException ignored) {
                // The data file remains protected by the hosting operating system's defaults.
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static List<String> defaultDeck() {
        int[] indexes = {0, 2, 3, 5, 7, 8, 9, 10, 15, 18};
        List<String> result = new ArrayList<>(40);
        for (int index : indexes) {
            for (int copy = 0; copy < 4; copy++) result.add(CARD_NAMES.get(index));
        }
        return result;
    }

    private static List<List<String>> initialDeckSlots(List<String> deck) {
        List<List<String>> slots = new ArrayList<>();
        slots.add(new ArrayList<>(deck));
        for (int i = 1; i < DECK_SLOT_COUNT; i++) slots.add(new ArrayList<>());
        return slots;
    }

    private static List<String> cardNames() {
        List<String> names = new ArrayList<>();
        for (ChronoClash.Card card : ChronoClash.getCardCatalog()) names.add(card.name);
        return Collections.unmodifiableList(names);
    }

    private static final class Account {
        final String username;
        final byte[] salt;
        final byte[] passwordHash;
        int wins;
        int losses;
        int storyUnlockedChapter;
        List<String> deck;
        List<List<String>> deckSlots;

        Account(String username, byte[] salt, byte[] passwordHash, int wins, int losses,
                int storyUnlockedChapter,
                List<String> deck, List<List<String>> deckSlots) {
            this.username = username;
            this.salt = salt;
            this.passwordHash = passwordHash;
            this.wins = wins;
            this.losses = losses;
            this.storyUnlockedChapter = storyUnlockedChapter;
            this.deck = deck;
            this.deckSlots = deckSlots;
        }
    }

    private static final class Session {
        final String username;
        final long expiresAt;

        Session(String username, long expiresAt) {
            this.username = username;
            this.expiresAt = expiresAt;
        }
    }

    private static final class BadRequest extends RuntimeException {
        private static final long serialVersionUID = 1L;

        BadRequest(String message) { super(message); }
    }

    private static final class Unauthorized extends RuntimeException {
        private static final long serialVersionUID = 1L;

        Unauthorized(String message) { super(message); }
    }
}
