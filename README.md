# Football Club & Tournament Management System
**足球俱乐部与锦标赛管理系统（Java 21 + JavaFX 桌面应用）**

A role-based JavaFX desktop application that centralizes daily football club administration, squad & coaching operations, player contracts & transfers, tournament fixtures, match officiating, and restricted medical records.  
本项目是一个基于角色的桌面端管理系统，完整覆盖账户认证与邮箱验证、俱乐部与员工管理、合同与转会记录、锦标赛与比赛裁判执法、教练组训练与医疗隐私隔离等核心业务（严格对齐 `doc/` 下的 UML 类图、用例图与 SRS 需求文档 FR-01 ~ FR-15、NFR-01 ~ NFR-05）。

---

## 1. System Architecture & 5 Core UML Design Choices / 系统架构与 5 大设计选择

### Layered Architecture / 分层架构
The project follows a clean, easy-to-read layered desktop architecture without over-engineering:
- **`com.football.model`** — Domain entities, inheritance hierarchies, enums, Composition & Aggregation relationships.
- **`com.football.repository`** — Singleton in-memory `DataStore` implementing `DataRepository`, plus `DatabaseConfig` placeholder ready for PostgreSQL / Google Cloud SQL JDBC integration.
- **`com.football.service`** — Role-based business logic (`AuthService`, `ClubService`, `TournamentService`) enforcing security boundaries (NFR-01), medical privacy (NFR-02), and append-only historical records (NFR-05).
- **`com.football.ui`** — Pure native JavaFX desktop views (`LoginView`, `DashboardView`, `OverviewTab`, and one dedicated class per role tab).

### 5 Core UML Design Choices / 对应 UML 类图的 5 个核心设计选择
1. **Abstract Inheritance Hierarchy (`User` → `ClubMember`) / 抽象继承消除代码重复**  
   Shared login attributes (`userId`, `name`, `email`, `passwordHash`, `isEmailValidated`) live in abstract `User`, while shared club member fields (`age`, `sex`, protected `medicalCondition`, `0..1` active `Contract`) live in abstract `ClubMember`.
2. **Specialized Coach Subclasses (`TeamCoach`, `SubCoach`, `HealthCoach`) / 教练职责精细拆分**  
   Splitting abstract `Coach` enforces clear role boundaries (NFR-01 & NFR-02): `TeamCoach` manages rosters/captains/formations, `SubCoach` edits technical notes/ratings, and **only `HealthCoach`** can view or update protected `medicalCondition` notes (`#setMedicalCondition`).
3. **Composition (`◆`) vs. Aggregation (`◇`) / 组合与聚合的生命周期区分**  
   - **Composition**: `Tournament ◆— Match ◆— CardRecord` — deleting a `Tournament` cascades and deletes its owned `Match` fixtures and `CardRecord`s.
   - **Aggregation**: `Team ◇— Player` and `Team ◇— Coach` — deleting a `Team` preserves all `Player` and `Coach` objects so they can join other teams.
4. **Separate Historical Record Entities / 独立历史记录类（NFR-05）**  
   `TransferRecord`, `CardRecord`, and archived `Contract`s are stored in separate append-only lists rather than overwriting fields on `Player`, preserving full career history.
5. **Java Enums for Strict Data Validity / 枚举约束数据合法性（NFR-03）**  
   Fixed domain values are enforced at compile time via `PlayerPosition`, `CardType`, `MatchStatus`, and `TeamStatus`.

---

## 2. Tech Stack / 技术栈

- **Language**: Java 21 (LTS)
- **Build Tool**: Apache Maven 3.x
- **Desktop GUI**: JavaFX 21 (`javafx-controls`, `javafx-fxml`, pure JavaFX native components)
- **Packaging**: `javafx-maven-plugin` & `maven-shade-plugin` (runnable shaded JAR)
- **Testing**: JUnit 5
- **Version Control**: Git / GitHub
- **Database Extension Hook**: JDBC-ready `DataRepository` & `DatabaseConfig` (PostgreSQL / Google Cloud SQL)

---

## 3. Default Demo Accounts / 默认 6 角色演示账号

All 6 test accounts are pre-loaded and pre-verified on startup. The Login screen also includes **6 One-Click Quick Login buttons (一键快捷登录)** for fast role switching during live demos.

| Role / 角色 | Name / 姓名 | Email / 邮箱 | Password / 密码 | Key Permissions / 核心权限 |
| :--- | :--- | :--- | :--- | :--- |
| **Administrator** | Alice Martin | `admin@club.com` | `123456` | User role permissions (FR-05), Tournament & Fixture CRUD with cascade delete (FR-11) |
| **ClubManager** | Marc Dubois | `manager@club.com` | `123456` | Team/Player/Coach/Staff CRUD (FR-06~08), Contract renewals & history (FR-09), Transfers (FR-10) |
| **Referee** | Pierre Laurent | `referee@club.com` | `123456` | Record match scores & auto status `WIN/LOSS/DRAW` (FR-12), Issue cards (FR-13) |
| **TeamCoach** | Didier Moreau | `coach@club.com` | `123456` | Manage team roster, appoint captain, edit formation (FR-14) |
| **SubCoach** | Lucas Bernard | `subcoach@club.com` | `123456` | Edit player tactical descriptions, suggest ratings, log training (FR-15) |
| **HealthCoach** | Dr. Claire Rossi | `doctor@club.com` | `123456` | **Exclusive access** to view/edit private medical notes & evaluate fitness (FR-15, NFR-02) |

> **Medical Privacy Demo (NFR-02)**: When logged in as any role other than `HealthCoach`, the Overview Players table masks the medical column as `*** 仅限队医查看 ***`. Logging in as `HealthCoach` (`doctor@club.com`) unlocks real medical notes and fitness clearance controls.

---

## 4. How to Run & Package / 本地运行与打包命令

### Prerequisites / 环境要求
- JDK 21 (`java -version`)
- Apache Maven 3.8+ (`mvn -version`)

### Run Locally in Development Mode / 本地运行
```bash
mvn clean javafx:run
```

### Package as an Executable Desktop JAR / 打包为可直接运行的桌面程序
```bash
mvn clean package
```
After packaging succeeds, run the generated shaded JAR directly:
```bash
java -jar target/football-club-management-1.0-SNAPSHOT-shaded.jar
```

---

## 5. Project Structure / 项目目录结构

```text
.
├── doc/                          # UML class diagram, use case diagram, SRS, slides
├── pom.xml                       # Maven dependencies, javafx-maven-plugin & maven-shade-plugin
├── README.md                     # Project documentation
├── .gitignore                    # Ignored build artifacts, IDE & secret config files
└── src/main/
    ├── java/com/football/
    │   ├── Launcher.java         # Executable JAR entry point for maven-shade-plugin
    │   ├── MainApp.java          # JavaFX Application entry point
    │   ├── model/                # 4 Enums + 17 Domain & Role Entity classes
    │   ├── repository/           # DataStore (Singleton), DataRepository, DatabaseConfig
    │   ├── service/              # AuthService, ClubService, TournamentService
    │   └── ui/                   # LoginView, DashboardView, OverviewTab & 6 Role Tabs
    └── resources/
        └── style.css             # Modern desktop UI stylesheet
```
