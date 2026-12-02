# Battleships
 
A Java Battleships game with a hand-drawn paper look, a computer opponent, and online player-vs-player over TCP.
 
> **Note:** Developed and tested on **Linux Mint**. Windows compatibility is unknown.
 
---
 
## Overview
 
A complete Battleships game written in Java with a Swing interface:
 
- Play against a computer opponent or against another player over the network
- Place your ships interactively, with a live preview of the ship on the board
- A hand-drawn "paper and ink" interface built from custom Swing components
- Player profiles, hit statistics, a leaderboard, and a per-player match history stored in PostgreSQL
- The database can run locally in Docker or in the cloud (Aiven); the environment is chosen when the game starts
- A monolithic application: interface, game logic, network code, and data access in one codebase and one process
- Online matches over TCP using a small text protocol, a join handshake, and server-less hosting (one of the two players hosts)
- Automated JUnit 5 tests for the board, the AI, the protocol, the connection, and the handshake
### Game rules
 
- Each player has five ships (Carrier, Battleship, Destroyer, Submarine, Patrol Boat) placed on a $10 \times 10$ board
- Players take turns shooting at one cell of the opponent's board; the turn passes after every shot
- A match ends when every ship cell of one board has been hit
---
 
## Project Structure
 
```text
src/
|-- main/
|   |-- Main.java                       # Entry point
|   |-- model/
|   |   |-- Board.java                  # 10x10 grid: placement, shots, layout
|   |   |-- Cell.java                   # Ship / shot state of one cell
|   |   |-- ShipType.java               # The five ships and their lengths
|   |   |-- ShotResult.java             # HIT, MISS, ALREADY_SHOT
|   |   |-- MatchRecord.java            # One match: players, winner, statistics, times
|   |   `-- PlayerProfile.java          # Stored profile and statistics
|   |-- logic/
|   |   |-- ShipPlacer.java             # Random ship placement (computer)
|   |   |-- Placement.java              # A ship position and rotation
|   |   |-- PlacementInputProvider.java # Source of placements and moves
|   |   |-- ConsoleInputProvider.java   # Console implementation of the input provider
|   |   |-- MatchView.java              # What a controller needs from the screen
|   |   |-- MatchController.java        
|   |   |-- LocalMatchController.java   # Turn logic: player vs computer
|   |   |-- OnlineMatchController.java  # Turn logic: player vs player
|   |   `-- player/                     # Player, HumanPlayer, AIPlayer, RemotePlayer
|   |-- network/
|   |   |-- Connection.java             # Socket wrapper with a reader thread
|   |   |-- ConnectionListener.java     # Receives messages and disconnect events
|   |   |-- MessageChannel.java         # Minimal "send a message" interface
|   |   |-- protocol/                   # Message, MessageType, MessageSerializer, Role
|   |   |-- handshake/                  # Join handshake (session, result, failures)
|   |   |-- server/GameServer.java      # Host side: accepts one opponent
|   |   `-- client/GameClient.java      # Guest side: connects to a host
|   |-- database/                       # JDBC repositories and recipe.sql
|   `-- ui/
|       |-- MainMenu.java               # Window and screen navigation
|       |-- BoardPanel.java             # The board component (3 modes)
|       |-- ShipPlacerMenu.java         # Ship placement screen
|       |-- InGameMenu.java             # Match screen and end screen
|       |-- PlayerVSComputerMenu.java   # Start a match against the computer
|       |-- PlayerVSPlayerMenu.java     # Host / Join screen
|       |-- ProfileMenu.java            # Profiles
|       |-- LeaderboardMenu.java        # Ranking and match history
|       `-- design/                     # Paper and sketch styled components
|-- resources/                          # Icon and logo
`-- test/                               # JUnit 5 tests
```
 
At the top level of the repository:
 
- `compile.sh`, `run.sh [environment]`, `test.sh`, `clean.sh`: build, play (optionally with a chosen database), test, and clean
- `config/`: one `.env.<name>` file per database environment (`local`, `aiven`); the files contain credentials and are not committed
- `docker-compose.yml`: the local PostgreSQL database
- `lib/`: PostgreSQL JDBC driver and the JUnit console launcher
---
 
## Architecture
 
The game is a **monolith**: the interface, the game logic, the network code, and the data access live in one codebase and run as one Java process. There is no backend service to deploy; the only external component is the PostgreSQL database.
 
- Inside the monolith the code is split into layers, one package each: `ui` (Swing screens), `logic` (turn logic, computer opponent, ship placement), `model` (board, cells, records), `network` (connection, protocol, handshake), and `database` (JDBC repositories)
- Layers talk through plain method calls and a few small interfaces (`MatchView`, `MatchController`, `MessageChannel`, `ConnectionListener`), so they can be tested separately: the board, the protocol, the connection, and the handshake have JUnit tests that need no interface
- Online play has no central game server: the host's game opens the port and the opponent connects directly to it
- The database is the only shared state; with the cloud database, every installation configured with the same credentials uses the same profiles, leaderboard, and match history
---
 
## Algorithms
 
### Computer ship placement
 
- Keeps a list of free rectangular areas, initially the whole board
- For each ship, picks the largest free area that can still fit it
- Places the ship at a random position inside that area (random orientation, forced when only one fits)
- Splits the space around the ship into new free rectangles, which keeps the ships spread over the board
### Computer opponent
 
- **Hunt mode:** shoots at random cells of a checkerboard pattern (cells where row + column is even); every ship is at least two cells long, so it always covers one of them, which halves the search space
- **Target mode:** after a hit, the four neighbouring cells become candidates; when two hits line up, it continues along that line
- **Fallback:** when no candidates are left, shoots at any cell not tried yet
- Decisions are based only on the results of its own previous shots
### Ship placement interface
 
- A ghost of the selected ship follows the cursor: green if it fits, red if it leaves the board or overlaps another ship
- Rotate with right click, the mouse wheel; left click places the ship
- Every ship can be placed once; **READY** is enabled when all five are on the board
### Board rendering
 
- `BoardPanel` is a single custom component drawn with `paintComponent`, used in three modes: `PLACEMENT`, `ATTACK`, and `DEFENSE`
- The `DEFENSE` view has no interaction, so shots cannot land on your own board
- Each player owns one `Board` that stores the ships, the shots received, and the shots fired; the attack view draws the shots fired (green X = hit, red X = miss) and the defence view draws the ships and the shots received (red dot)
### Match architecture
 
- The turn logic is separated from the screen by two small interfaces: `MatchView` (implemented by the in-game screen) and `MatchController` (receives the player's clicks)
- `LocalMatchController` (computer opponent, with a short delay before it answers) and `OnlineMatchController` (network opponent) implement the same interface, so the same screen serves both modes
---
 
## Online Play
 
### Topology
 
- One player **hosts**: the game opens a port and shows a code of the form `address:port`
- The other player **joins** by typing that code; no separate server program is needed
- Transport is **TCP**: delivery and ordering of messages are guaranteed, which a turn-based game needs
### Protocol
 
One text message per line. Every incoming line is parsed and validated (known type, field count, coordinates between 0 and 9, layout length and characters); invalid lines are ignored.
 
| Message | Direction | Meaning |
| :--- | :--- | :--- |
| `JOIN_REQUEST Name` | guest → host | Guest introduces itself |
| `JOIN_ACCEPTED HOST Name` | host → guest | Host's name and who shoots first |
| `JOIN_REJECTED` | host → guest | Host refuses the guest |
| `SHIPS_READY` | both | Ship placement finished |
| `ATTACK 3 5` | attacker → defender | Shot at row 3, column 5 |
| `ATTACK_RESULT 3 5 HIT 0` | defender → attacker | Result, plus a game-over flag |
| `BOARD_REVEAL <layout>` | both, at the end | Ship layout, one character per cell |
 
### Handshake
 
- The TCP handshake is done by the operating system; the game adds its own on top: the guest sends `JOIN_REQUEST`, the host validates the name and answers with `JOIN_ACCEPTED` (choosing at random who shoots first) or `JOIN_REJECTED`
- Both sides use timeouts: a host that stays silent, or a candidate that sends garbage, never blocks the game
- The host keeps listening if a candidate fails, and stops listening once an opponent is accepted
- Either side can cancel while waiting
### Match flow
 
- Both players place their ships; **READY** sends `SHIPS_READY`, and the match starts when both are ready
- Each turn: the attacker sends `ATTACK`; the defender applies it to its own board and answers with `ATTACK_RESULT`
- Anything that does not fit the current stage (a shot out of turn, wrong coordinates, an unexpected message) is a protocol violation and ends the match
- When the game ends, both players send `BOARD_REVEAL`, so the end screen can show both boards
- Only the host writes the finished match and the updated statistics to the database
- If the opponent disconnects, the other player is taken back to the menu
### Threading
 
- A reader thread inside `Connection` parses incoming lines; the controller handles every message on the Swing event thread, so network code never touches the interface directly
- Messages that arrive before a listener is attached are queued, so nothing is lost between the handshake and the start of the match
---
 
## Database
 
PostgreSQL stores profiles, hit statistics, and matches. The same code runs against two kinds of database, and the one in use is chosen when the game starts:
 
| Command | Configuration file | Database |
| :--- | :--- | :--- |
| `./run.sh` | `config/.env.local` | PostgreSQL in the local Docker container |
| `./run.sh aiven` | `config/.env.aiven` | Managed PostgreSQL in the cloud (Aiven) |
 
- The first argument of `run.sh` is the environment name; `local` is the default, and any `config/.env.<name>` file can be selected the same way
- `run.sh` loads the selected file into the environment before it starts the game, and the database code reads the connection settings from there
- The connection URL has the form `jdbc:postgresql://HOST:PORT/DATABASE?user=USER&password=PASSWORD&sslmode=require`; the cloud database requires SSL
- The schema in `src/main/database/recipe.sql` has to exist on the database that is used, local or cloud
- The files in `config/` contain credentials and must not be committed to version control
---
 
## Requirements
 
- Java JDK 17+
- Docker with Docker Compose (local PostgreSQL database), or a PostgreSQL instance in the cloud such as Aiven
- A Linux shell for the helper scripts
- PostgreSQL JDBC driver and JUnit console launcher
---
 
## Usage
 
### 1. Choose a database
 
**Local (Docker):**
 
```bash
docker compose up -d
```
 
**Cloud (Aiven):**
 
- Create a PostgreSQL service and apply `src/main/database/recipe.sql` to it
- Put its connection settings in `config/.env.aiven`; the JDBC URL is built from the host, port, database name, user, and password shown in the service's connection information
The database schema is defined in `src/main/database/recipe.sql`.
 
### 2. Build and run
 
```bash
./compile.sh
./run.sh            # local database (config/.env.local)
./run.sh aiven      # cloud database (config/.env.aiven)
```
 
### 3. Create a profile
 
Open the profile menu (top-right icon on the home screen), create a profile, and select it.
Statistics and match history are saved per profile.
 
### 4. Player vs Computer
 
- Choose **Player vs Computer** and pick your profile
- Place your ships and press **READY**
- Click a cell of the large board to shoot; the computer answers after a short pause
### 5. Player vs Player
 
- **Host:** choose **Player vs Player**, press **HOST**, and send the displayed code to your opponent (it has the form `address:port`); **Cancel** stops waiting
- **Join:** type the code you received in the **Join Code** box and press **JOIN**
- After the handshake, both players place their ships and press **READY**
- To test on one computer, start two instances of the game and join `127.0.0.1:<port>`
- Online play currently works on the same machine and on the same local network (the port must not be blocked by a firewall)
### 6. Leaderboard
 
The leaderboard ranks players by their win/loss record, using a Bayesian score (see *Leaderboard ranking* above); select a player to see the match history, with a win or loss marked for every match.

### 7. Run the tests
 
```bash
./compile.sh
./test.sh
```
 
---
 
## Testing
 
JUnit 5 tests cover:
 
- Board logic: placement rules, shots, and conversion between a board and its layout string
- Ship placement for the computer and the computer opponent
- Protocol: serializing and parsing every message, and rejecting invalid input
- Connection: messages between two real sockets on the loopback interface (delivery, ordering, both directions, disconnection)
- Handshake logic
---
 
## Data Structure
 
```text
database (PostgreSQL: a local container started with docker compose, or a cloud instance)
|-- players    # name, correct hits, wrong hits
`-- matches    # both players, winner, total correct/wrong hits, start and end time
```
 
The schema is in `src/main/database/recipe.sql`. Compiled classes are written to `bin/`.
 
---
 
## Development
 
- Developed entirely in **Neovim** on Linux Mint
- Compiled and run with a standard JDK through shell scripts, no IDE used
- Swing for the interface, plain JDBC for the database (local or cloud PostgreSQL), plain `java.net` sockets for the network, and no frameworks
- The game logic, the computer opponent, ship placement, and the network protocol are implemented from scratch
---
 
## Coming Soon
 
- **Internet play:** matches against opponents anywhere on the internet, not only on the same local network, without opening ports manually
 
