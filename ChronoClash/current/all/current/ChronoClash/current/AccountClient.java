package ChronoClash.current;

import java.io.StringReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

final class AccountClient {
    static final int DECK_SLOT_COUNT = 5;
    private final URI baseUri;
    private final HttpClient httpClient;
    private String token;

    AccountClient() {
        String configuredUrl = System.getProperty(
            "chronoclash.api.url", "http://127.0.0.1:8080").trim();
        this.baseUri = validateBaseUri(configuredUrl);
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    }

    synchronized boolean isSignedIn() {
        return token != null;
    }

    int embeddedLocalServerPort() {
        if (!baseUri.getScheme().equalsIgnoreCase("http")
            || !baseUri.getHost().equals("127.0.0.1")
            || !baseUri.getRawPath().equals("/")) {
            return -1;
        }
        int port = baseUri.getPort() == -1 ? 80 : baseUri.getPort();
        return port > 1024 && port <= 65535 ? port : -1;
    }

    synchronized void register(String username, char[] password) throws Exception {
        authenticate("/api/register", username, password);
    }

    synchronized void login(String username, char[] password) throws Exception {
        authenticate("/api/login", username, password);
    }

    synchronized void logout() {
        if (token == null) return;
        try {
            send("/api/logout", "", true);
        } catch (Exception ignored) {
            // The local token is cleared even when the network is unavailable.
        }
        token = null;
    }

    synchronized Profile loadProfile() throws Exception {
        String response = send("/api/profile", "", true);
        Properties properties = new Properties();
        properties.load(new StringReader(response));
        String username = properties.getProperty("username");
        String rawDeck = properties.getProperty("deck", "");
        List<String> cards = new ArrayList<>();
        if (!rawDeck.isEmpty()) {
            for (String card : rawDeck.split(",", -1)) cards.add(card);
        }
        List<List<String>> deckSlots = new ArrayList<>();
        for (int slot = 1; slot <= DECK_SLOT_COUNT; slot++) {
            String rawSlot = properties.getProperty("deckSlot" + slot, "");
            List<String> slotCards = new ArrayList<>();
            if (!rawSlot.isEmpty()) {
                for (String card : rawSlot.split(",", -1)) slotCards.add(card);
            }
            deckSlots.add(slotCards);
        }
        return new Profile(username,
            Integer.parseInt(properties.getProperty("wins")),
            Integer.parseInt(properties.getProperty("losses")),
            cards, deckSlots,
            Integer.parseInt(properties.getProperty("storyUnlockedChapter", "1")));
    }

    synchronized void saveDeck(List<String> cardNames) throws Exception {
        if (cardNames.size() != 40) throw new IllegalArgumentException("A saved deck must contain 40 cards.");
        send("/api/deck", "cards=" + formValue(String.join(",", cardNames)), true);
    }

    synchronized void saveDeckSlot(int slot, List<String> cardNames) throws Exception {
        if (slot < 1 || slot > DECK_SLOT_COUNT) {
            throw new IllegalArgumentException("Deck slot must be from 1 to " + DECK_SLOT_COUNT + ".");
        }
        if (cardNames.size() != 40) throw new IllegalArgumentException("A saved deck must contain 40 cards.");
        send("/api/deck-slot", "slot=" + slot + "&cards=" + formValue(String.join(",", cardNames)), true);
    }

    synchronized void recordResult(boolean won) throws Exception {
        send("/api/result", "result=" + (won ? "win" : "loss"), true);
    }

    synchronized void saveStoryProgress(int unlockedChapter) throws Exception {
        if (unlockedChapter < 1 || unlockedChapter > 16) {
            throw new IllegalArgumentException("Unlocked story chapter must be from 1 to 16.");
        }
        send(
            "/api/story-progress",
            "unlockedChapter=" + unlockedChapter,
            true);
    }

    private void authenticate(String path, String username, char[] password) throws Exception {
        if (password == null) throw new IllegalArgumentException("Password is required.");
        String passwordValue = new String(password);
        String response = send(path,
            "username=" + formValue(username) + "&password=" + formValue(passwordValue), false);
        if (response.isEmpty() || response.length() > 128) {
            throw new IllegalStateException("The account service returned an invalid session.");
        }
        token = response;
    }

    private String send(String path, String body, boolean authenticated) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(baseUri.resolve(path))
            .timeout(Duration.ofSeconds(8))
            .header("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
            .header("Cache-Control", "no-store")
            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        if (authenticated) {
            if (token == null) throw new IllegalStateException("Sign in to continue.");
            request.header("Authorization", "Bearer " + token);
        }
        HttpResponse<String> response = httpClient.send(
            request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new AccountServiceException(response.body().isBlank()
                ? "Account service request failed (" + response.statusCode() + ")."
                : response.body().trim());
        }
        return response.body().trim();
    }

    private static String formValue(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static URI validateBaseUri(String configuredUrl) {
        URI uri;
        try {
            uri = URI.create(configuredUrl.endsWith("/") ? configuredUrl : configuredUrl + "/");
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid chronoclash.api.url.", e);
        }
        if (!uri.isAbsolute() || uri.getHost() == null || uri.getUserInfo() != null
            || uri.getQuery() != null || uri.getFragment() != null
            || !(uri.getScheme().equalsIgnoreCase("https") || uri.getScheme().equalsIgnoreCase("http"))) {
            throw new IllegalArgumentException("Account API URL must be an HTTP(S) base URL.");
        }
        String host = uri.getHost();
        boolean localHost = host.equalsIgnoreCase("localhost") || host.equals("127.0.0.1")
            || host.equals("::1");
        if (uri.getScheme().equalsIgnoreCase("http") && !localHost) {
            throw new IllegalArgumentException("Online account API URLs must use HTTPS.");
        }
        if (!uri.getRawPath().equals("/") && uri.getRawPath().endsWith("/")) return uri;
        if (!uri.getRawPath().equals("/")) {
            throw new IllegalArgumentException("Account API URL must not include a path.");
        }
        return uri;
    }

    static final class Profile {
        final String username;
        final int wins;
        final int losses;
        final int storyUnlockedChapter;
        final List<String> deck;
        final List<List<String>> deckSlots;

        Profile(
            String username,
            int wins,
            int losses,
            List<String> deck,
            List<List<String>> deckSlots,
            int storyUnlockedChapter) {
            this.username = username;
            this.wins = wins;
            this.losses = losses;
            this.deck = deck;
            this.deckSlots = deckSlots;
            this.storyUnlockedChapter = storyUnlockedChapter;
        }
    }

    static final class AccountServiceException extends Exception {
        private static final long serialVersionUID = 1L;

        AccountServiceException(String message) { super(message); }
    }
}
