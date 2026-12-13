# ChronoClash online accounts

The account service stores usernames, salted PBKDF2 password hashes, saved 40-card
decks, win/loss totals, and story unlock progress. Story progress is synced to the
account after each story victory and follows the account across devices. Session
tokens are held in memory and expire after 12 hours; users sign in again after a
server restart or expiration.

## Run the account service

Use Java 17 or newer. From the repository root, compile the game and service:

```sh
mkdir -p out
javac -d out ChronoClash/current/ChronoClash/current/ChronoClash.java \
  ChronoClash/current/ChronoClash/current/AccountClient.java \
  ChronoClash/current/ChronoClash/current/AccountServer.java
```

For local play, you can instead start the complete game from the `current`
directory with `./run-chronoclash.sh`. It compiles the game, account client, and
account server together, then launches ChronoClash. The game starts the local
account service automatically; do not launch `AccountServer` separately.
In VS Code, open the `current` directory as the workspace and select
**ChronoClash (accounts auto-start)** from Run and Debug.

Start the service on the same machine as a reverse proxy that terminates HTTPS:

```sh
java -cp out ChronoClash.current.AccountServer \
  --host 127.0.0.1 --port 8080 --data /var/lib/chronoclash/accounts.properties
```

The data file contains password hashes and account data. Protect it and its
directory with operating-system permissions, and include it in secure backups.
The service binds to loopback by default; do not expose its plain HTTP port to
the public internet. Configure a reverse proxy with HTTPS and forward requests
to `127.0.0.1:8080`. Use an HTTPS certificate trusted by clients.

## Connect the game

By default, the game connects to `http://127.0.0.1:8080`. If no service is
running there, the game starts its account service automatically and stores
local account data under `~/.chronoclash/accounts.properties`. This supports
single-computer testing without starting a second process.

For accounts shared between players or computers, deploy the account service
behind HTTPS as described above. Local auto-start is only for loopback URLs.
For players using a deployed service, start the game with the public HTTPS base
URL:

```sh
java -Dchronoclash.api.url=https://accounts.example.com \
  -cp out ChronoClash.current.ChronoClash
```

The game rejects non-HTTPS account URLs unless the hostname is `localhost`,
`127.0.0.1`, or `::1`. Passwords, decks, and account profiles are not written to
the game client's local files. Story unlock progress from earlier game versions
is imported from this device at sign-in and then stored with the account.

New accounts start with a 40-card deck and five account-synced deck slots. The
Deck Builder can load and save each slot, and includes a starter deck for every
unlocked set. Confirming a custom account deck saves it as the active account
deck; wins and losses are recorded when a match ends. Story unlock progress is
account-specific; existing account files without story progress start at chapter
1. The current progress counter includes matches played against the computer,
local pass-and-play, or online opponents.
