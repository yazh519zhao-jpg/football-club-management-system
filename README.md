# Football Club & Tournament Management System

A role-based JavaFX desktop application (Java 21 + Maven) designed to centralize daily football club administration, squad and coaching operations, player contracts and transfers, tournament fixtures, match officiating, and restricted medical records.

This implementation is aligned with the project's UML Class Diagram, Use Case Diagram, and Software Requirements Specification (SRS: FR-01 through FR-15 and NFR-01 through NFR-05) located in `doc/`.

---

## 1. System Architecture & 5 Core UML Design Choices

### Layered Architecture
The application uses a clean, readable layered architecture designed for maintainability and clear code walkthroughs:

- **`com.football.model`** — Core domain entities, abstract inheritance hierarchies, enums, and Composition / Aggregation relationships.
- **`com.football.repository`** — `PostgresRepository` (pure PostgreSQL JDBC with automatic schema initialization) coordinated by the Singleton `DataStore` with smooth fallback to Offline Demo Mode.
- **`com.football.service`** — Role-based business services (`AuthService`, `ClubService`, `TournamentService`) enforcing role boundaries (NFR-01), medical data privacy (NFR-02), and append-only historical records (NFR-05).
- **`com.football.ui`** — Pure native JavaFX desktop views (`LoginView`, `DashboardView`, `OverviewTab`, and one dedicated class per role workspace).

### 5 Core UML Design Choices
1. **Abstract Inheritance Hierarchy (`User` -> `ClubMember`)**  
   Shared authentication fields (`userId`, `name`, `email`, `passwordHash`, `isEmailValidated`) live in abstract `User`, while shared club personnel fields (`age`, `sex`, `protected medicalCondition`, and `0..1` active `Contract`) live in abstract `ClubMember`, eliminating code duplication (NFR-04).
2. **Specialized Coach Hierarchy (`TeamCoach`, `SubCoach`, `HealthCoach`)**  
   Splitting abstract `Coach` enforces strict role separation (NFR-01 & NFR-02): `TeamCoach` manages rosters, captains, and formations; `SubCoach` edits technical descriptions and rating suggestions; and **only `HealthCoach`** can view or update protected `medicalCondition` notes via `#setMedicalCondition`.
3. **Composition vs. Aggregation**  
   - **Composition**: `Tournament` owns `Match`, and `Match` owns `CardRecord`. Deleting a `Tournament` cascades and removes all of its owned `Match` fixtures and `CardRecord`s.
   - **Aggregation**: `Team` aggregates `Player` and `Coach`. Deleting a `Team` detaches its players and coaches without deleting them from the system.
4. **Separate Historical Record Entities (NFR-05)**  
   `TransferRecord`, `CardRecord`, and archived previous `Contract` objects are stored as separate append-only lists instead of overwriting fields on `Player`, preserving full career history.
5. **Java Enums for Data Validity (NFR-03)**  
   Fixed domain options are strictly enforced via `PlayerPosition`, `CardType`, `MatchStatus`, and `TeamStatus`.

---

## 2. Tech Stack

- **Language**: Java 21 (LTS)
- **Build Tool**: Apache Maven 3.8+
- **Desktop GUI**: JavaFX 21 (`javafx-controls`, `javafx-fxml`, pure native JavaFX components)
- **Lightweight Web Portal**: Javalin 6.x + Jackson + static HTML/CSS/JS (`src/main/resources/web/`, zero Node.js build step)
- **Container & Cloud Deployment**: Multi-stage `Dockerfile` ready for Google Cloud Run
- **Packaging**: `javafx-maven-plugin` & `maven-shade-plugin` (standalone runnable shaded JAR)
- **Testing**: JUnit 5
- **Version Control**: Git / GitHub
- **Database**: Google Cloud SQL (PostgreSQL via `org.postgresql:postgresql` JDBC driver, pure `PreparedStatement`) with automatic offline in-memory fallback

---

## 3. Default Demo Accounts

All 6 demo accounts are pre-loaded and pre-verified at startup. The login screen also provides **6 One-Click Demo Quick Login buttons** for rapid role switching during live demonstrations.

| Role | Name | Email | Password | Key Permissions |
| :--- | :--- | :--- | :--- | :--- |
| **Administrator** | Alice Martin | `admin@club.com` | `123456` | User role permissions (FR-05), Tournament & Fixture CRUD with cascade delete (FR-11) |
| **ClubManager** | Marc Dubois | `manager@club.com` | `123456` | Team/Player/Coach/Staff CRUD (FR-06 to FR-08), Contract renewals & history (FR-09), Transfers (FR-10) |
| **Referee** | Pierre Laurent | `referee@club.com` | `123456` | Record match scores & auto status `WIN/LOSS/DRAW` (FR-12), Issue disciplinary cards (FR-13) |
| **TeamCoach** | Didier Moreau | `coach@club.com` | `123456` | Manage team roster, appoint captain, edit tactical formation (FR-14) |
| **SubCoach** | Lucas Bernard | `subcoach@club.com` | `123456` | Edit player tactical descriptions, suggest ratings, log training sessions (FR-15) |
| **HealthCoach** | Dr. Claire Rossi | `doctor@club.com` | `123456` | **Exclusive access** to view/edit private medical notes and evaluate fitness (FR-15, NFR-02) |

> **Medical Privacy Demo (NFR-02)**: For every role other than `HealthCoach`, the Overview Players table masks the medical column as `*** Restricted: HealthCoach Only ***`. Signing in as `HealthCoach` (`doctor@club.com`) unlocks real medical notes and fitness clearance evaluations.

---

## 4. How to Run & Package

### Prerequisites
- JDK 21 (`java -version`)
- Apache Maven 3.8+ (`mvn -version`)

### Configure Google Cloud SQL (Optional — Multi-User Sync)
Copy `db.properties.example` to `db.properties` in the project root (or `src/main/resources/db.properties`) and fill in your PostgreSQL connection details:
```properties
db.url=jdbc:postgresql://<CLOUD_SQL_IP>:5432/football_club?sslmode=require
db.user=postgres
db.password=YOUR_PASSWORD
```
- On startup, `PostgresRepository` automatically creates all 10 relational tables (`users`, `teams`, `players`, `coaches`, `staff`, `contracts`, `tournaments`, `matches`, `card_records`, `transfer_records`) and seeds the default demo dataset if `users` is empty.
- The top bar displays a live status badge (**`Cloud SQL Connected`** in green or **`Offline Demo Mode`** in orange) and a **`Refresh Data`** button to pull updates made by other online users.
- Note: `db.properties` is listed in `.gitignore` and is never committed to GitHub.

### Run Locally in Development Mode
```bash
mvn clean javafx:run
```

### Package as a Standalone Executable JAR (Desktop + Web)
```bash
mvn clean package
```
Once packaging completes, you can launch either the **JavaFX Desktop App** or the **Javalin Web Portal**:

```bash
# 1. Launch JavaFX Desktop Application
java -jar target/football-club-management-1.0-SNAPSHOT-shaded.jar

# 2. Launch Lightweight Web Portal (default http://localhost:8080, or set PORT env var)
java -cp target/football-club-management-1.0-SNAPSHOT-shaded.jar com.football.WebMain
```

### Deploy Web Portal to Google Cloud Run
```bash
gcloud run deploy football-club-portal \
  --source . \
  --region europe-west9 \
  --allow-unauthenticated \
  --set-env-vars "FOOTBALL_DB_URL=jdbc:postgresql://<CLOUD_SQL_IP>:5432/football_club?sslmode=require,FOOTBALL_DB_USER=postgres,FOOTBALL_DB_PASSWORD=<YOUR_PASSWORD>"
```

---

## 5. Project Structure

```text
.
├── doc/                          # UML class diagram, use case diagram, SRS, presentation slides
├── Dockerfile                    # Multi-stage container build for Google Cloud Run
├── .dockerignore                 # Excludes local target/, .git/, and db.properties from image
├── db.properties.example         # Template for Google Cloud SQL (PostgreSQL) configuration
├── pom.xml                       # Maven dependencies (JavaFX, PostgreSQL JDBC, Javalin 6)
├── README.md                     # Project documentation
├── .gitignore                    # Ignored Maven build outputs, IDE & secret config files (incl. db.properties)
└── src/main/
    ├── java/com/football/
    │   ├── Launcher.java         # Non-Application main entry point for shaded desktop JAR
    │   ├── MainApp.java          # JavaFX Desktop Application entry point
    │   ├── WebMain.java          # Lightweight Javalin 6.x Web Portal entry point (Cloud Run ready)
    │   ├── model/                # 4 Enums + 17 Domain & Role Entity classes
    │   ├── repository/           # DataStore, PostgresRepository, DataRepository, DatabaseConfig
    │   ├── service/              # AuthService, ClubService, TournamentService
    │   └── ui/                   # JavaFX LoginView, DashboardView, OverviewTab & 6 Role Tabs
    └── resources/
        ├── db.properties.example # Classpath database config template
        ├── style.css             # JavaFX Desktop UI stylesheet
        └── web/                  # Static Web Portal (index.html, app.css, app.js)
```
