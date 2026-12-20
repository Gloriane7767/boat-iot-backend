# SensorWatch Backend: Step-by-Step Development Guide

This guide rebuilds the backend **from an empty folder to a finished application** in six steps. Each step matches one Git branch and one pull request. Follow it in order and you will end up with the same application, and you will understand every class you wrote.

## How to read this guide

Every step has the same layout: **Goal → Concepts → Files (in the order you create them) → Test it → Commit.**

- The code is complete. Copy it as it is.
- The base package is `com.gloriane.boatiotbackend`. If yours is different, change it everywhere. In IntelliJ, `Alt+Enter` on a red import fixes most problems.
- Entities live in a package called `entity` (many projects call it `model`, and both are fine).
- Some files change over several steps. Where a later step **replaces** lines, the old code is kept as a comment so you can see what changed.

| Marker in the code | Meaning |
| --- | --- |
| `// [NEW – STEP 5]` | this line was **added** in step 5 |
| `// [OLD – STEP 3]` followed by commented-out code | the code as it was; it was **replaced** by the code under it |
| `// explanation` at the end of a line | what that line does, in plain words |

Where a step only **adds** lines, they are tagged `NEW` and nothing is commented out. In your own project, delete the commented-out old code, or keep it as notes.

## Contents

0. [The big picture](#0-the-big-picture)
1. [Tools to install](#1-tools-to-install)
2. [Git workflow](#2-git-workflow)
3. [Step 1: Project setup](#step-1-project-setup)
4. [Step 2: Data model](#step-2-data-model)
5. [Step 3: REST API](#step-3-rest-api)
6. [Step 4: JWT security](#step-4-jwt-security)
7. [Step 5: Simulator and alert engine](#step-5-simulator-and-alert-engine)
8. [Step 6: Live updates with WebSocket](#step-6-live-updates-with-websocket)
9. [Final configuration and checklist](#final-configuration-and-checklist)
10. [Glossary](#glossary)
11. [Troubleshooting](#troubleshooting)
12. [What comes next](#what-comes-next)

---

## 0. The big picture

**What we build:** a backend that receives sensor readings, stores them, raises alerts when a limit is crossed, and pushes everything live to connected clients.

```
                       ┌────────────────────────────────────────────────┐
  Sensor simulator ───▶│                                                │
  (scheduled job)      │   ReadingService ──▶ PostgreSQL (saves data)   │
                       │         │                                      │
  Postman / dashboard ─┤         ├──▶ AlertEngine ──▶ PostgreSQL (alerts)│
  (REST + JWT token)   │         │                                      │
                       │         └──▶ WebSocket topics ──▶ live clients │
                       └────────────────────────────────────────────────┘
```

**The layer rule.** Code is split into layers. A request always travels in one direction:

```
controller  ──▶  service  ──▶  repository  ──▶  database
(HTTP only)      (the logic)    (data access)
```

| Package | Job | Restaurant comparison |
| --- | --- | --- |
| `controller` | receives HTTP requests and returns responses | the waiter |
| `service` | business logic and decisions | the chef |
| `repository` | reads and writes the database | the pantry |
| `entity` | describes the database tables | the recipe cards |
| `dto` | shapes of the data going in and out of the API | the menu and the plate |
| `exception` | turns errors into clean responses | the complaints desk |
| `config` | switches features on and sets the rules | the kitchen setup |
| `simulator` | generates fake sensor data | a robot customer |

**The finished project, and the step that created each file**

```
boat-iot-backend/
├── pom.xml                                    step 1 (JWT library added in step 4)
├── src/main/resources/application.yml         step 1 (edited in steps 4, 5, 6)
└── src/main/java/com/gloriane/boatiotbackend/
    ├── BoatIotBackendApplication.java         step 1 (generated)
    ├── config/
    │   ├── SecurityConfig.java                step 3 → rewritten in 4 → extended in 6
    │   ├── JwtAuthFilter.java                 step 4
    │   ├── DataSeeder.java                    step 4
    │   ├── SchedulingConfig.java              step 5
    │   ├── StompAuthInterceptor.java          step 6
    │   └── WebSocketConfig.java               step 6
    ├── controller/
    │   ├── DeviceController.java              step 3
    │   ├── ReadingController.java             step 3
    │   ├── AlertRuleController.java           step 3
    │   ├── AuthController.java                step 4
    │   └── AlertController.java               step 5
    ├── dto/
    │   ├── DeviceRequest / DeviceResponse     step 3
    │   ├── ReadingRequest / ReadingResponse   step 3
    │   ├── AlertRuleRequest / AlertRuleResponse   step 3
    │   ├── LoginRequest / LoginResponse       step 4
    │   ├── AlertResponse                      step 5
    │   └── ReadingEvent                       step 6
    ├── entity/
    │   ├── Role / DeviceStatus / Operator     step 2 (enums)
    │   └── AppUser / Device / Reading / AlertRule / Alert   step 2
    ├── exception/
    │   ├── ResourceNotFoundException.java     step 3
    │   └── GlobalExceptionHandler.java        step 3 → extended in 4
    ├── repository/                            step 2 (extended in step 5)
    ├── service/
    │   ├── DeviceService / ReadingService / AlertRuleService   step 3 (changed in 5, 6)
    │   ├── JwtService / CustomUserDetailsService / AuthService step 4
    │   ├── AlertEngine / AlertService         step 5
    │   └── LiveUpdatePublisher                step 6
    └── simulator/SensorSimulator.java         step 5

src/test/java/com/gloriane/boatiotbackend/
    ├── BoatIotBackendApplicationTests.java    step 1 (generated, needs the database)
    └── service/  DeviceServiceTest (3→5), JwtServiceTest (4), AuthServiceTest (4),
                  AlertEngineTest (5), ReadingServiceTest (6)
```

---

## 1. Tools to install

| Tool | Why | Check it works |
| --- | --- | --- |
| **JDK 25** (for example Eclipse Temurin from adoptium.net) | runs and compiles Java | `java -version` |
| **IntelliJ IDEA** (the free Community edition is enough) or VS Code with the Java extensions | code editor | open the IDE |
| **Docker Desktop** | runs PostgreSQL without installing it | `docker --version`, then keep Docker Desktop open |
| **Git** and a GitHub account | version control | `git --version` |
| **Postman** | send requests to the API | open the app |
| **Node.js 20+** | only for the small WebSocket test client in step 6 | `node --version` |

Maven does not need installing, because the project includes the **Maven wrapper** (`mvnw`).

---

## 2. Git workflow

One branch per step, merged through a pull request. The branch names used in this project:

| Step | Branch |
| --- | --- |
| 1 and 2 | `feature/01-project-setup-data-model` |
| 3 | `feature/02-REST-API-services-controllers-DTOs-for-devices-unit-tests` and `feature/03-device-testing` |
| 4 | `feature/04-jwt-security` |
| 5 | `feature/05-simulator-alerts` |
| 6 | `feature/06-websocket` |

Daily routine:

```bash
git switch master                      # start from the main branch
git pull                               # get the latest version
git switch -c feature/xx-name          # create your branch
# ...write code, then, after each small piece that works:
git status                             # look at what changed BEFORE adding
git add path/to/files
git commit -m "feat: short description"
git push -u origin feature/xx-name     # then open a pull request on GitHub
```

Habits that save you trouble: run `git status` before every `git add`, run `git branch --show-current` before every commit (it must not say `master`), and never commit secrets, `target/` or `.idea/`.

---

# Step 1: Project setup

**Goal:** an empty Spring Boot application that starts and connects to a PostgreSQL database.

**Concepts**

- **Spring Boot** is a framework that sets up a Java web application for you.
- **Maven** downloads libraries and builds the project. The libraries you need are listed in `pom.xml`.
- **Docker** runs PostgreSQL in a container, a small isolated box, so you do not install a database on your computer.

## 1.1 Generate the project

Go to **start.spring.io** (Spring Initializr) and choose:

| Field | Value |
| --- | --- |
| Project | Maven |
| Language | Java |
| Spring Boot | the latest stable 4.x (this project uses 4.2.0) |
| Group | `com.gloriane` |
| Artifact / Name | `boat-iot-backend` |
| Package name | `com.gloriane.boatiotbackend` |
| Packaging | Jar |
| Java | 25 |

Add these **dependencies** (tick the boxes; do not type them by hand, because their exact names differ slightly between Spring Boot versions):

| Dependency | What it gives you |
| --- | --- |
| Spring Web | receive HTTP requests, build REST controllers |
| Spring Data JPA | talk to the database with Java objects (Hibernate underneath) |
| PostgreSQL Driver | the connector to PostgreSQL |
| Spring Security | login, passwords and protecting URLs |
| WebSocket | live two-way messaging (used in step 6) |
| Validation | checks like "this field must not be empty" |
| Lombok | writes boring code (getters, setters, constructors) for you |

Click **Generate**, unzip the project, and open it in IntelliJ (**File → Open**, choose the folder containing `pom.xml`, then **Trust Project**). Wait for Maven to finish downloading.

> **Lombok in IntelliJ:** go to **Settings → Build, Execution, Deployment → Compiler → Annotation Processors** and tick **Enable annotation processing**. Without it, `@Getter` and `@Data` show red errors.

The generated main class needs no changes:

```java
package com.gloriane.boatiotbackend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication                     // switches on Spring Boot's automatic setup
public class BoatIotBackendApplication {
    public static void main(String[] args) {
        SpringApplication.run(BoatIotBackendApplication.class, args);   // starts the whole application
    }
}
```

## 1.2 Start PostgreSQL in Docker

Open **Docker Desktop** and wait until it says Docker is running. Then, in any terminal, run this **once**, as a single line:

```bash
docker run --name sensorwatch-db -e POSTGRES_DB=sensorwatch -e POSTGRES_USER=sensorwatch -e POSTGRES_PASSWORD=sensorwatch -p 5432:5432 -v sensorwatch-data:/var/lib/postgresql/data -d postgres:16
```

| Part | Meaning |
| --- | --- |
| `--name sensorwatch-db` | the container's name, so you can start and stop it later |
| `-e POSTGRES_DB / USER / PASSWORD` | creates the database `sensorwatch` with this user and password on first start |
| `-p 5432:5432` | makes the database reachable from your computer on port 5432 |
| `-v sensorwatch-data:...` | stores the data in a Docker volume, so it survives restarts |
| `-d` | runs in the background |
| `postgres:16` | the image (PostgreSQL version 16) |

Everyday commands:

```bash
docker ps                       # is it running?
docker start sensorwatch-db     # start it again after a reboot (do NOT repeat docker run)
docker stop sensorwatch-db
docker logs sensorwatch-db      # look here if something fails
```

## 1.3 Configure the application

Rename `src/main/resources/application.properties` to **`application.yml`** and replace its contents.

> YAML uses **two spaces** per indentation level and never tabs. Leave no extra blank lines at the end of the file.

```yaml
server:
  port: 8081                 # we use 8081 because 8080 was busy on the author's computer (8080 also works)

spring:
  application:
    name: boat-iot-backend   # generated by Spring Initializr
  datasource:
    url: jdbc:postgresql://localhost:5432/sensorwatch   # where the database lives
    username: sensorwatch                                # must match POSTGRES_USER above
    password: sensorwatch                                # must match POSTGRES_PASSWORD above
  jpa:
    hibernate:
      ddl-auto: update       # Hibernate creates and updates the tables from our entity classes
    show-sql: true           # print every SQL statement in the console (great for learning)
```

> Older tutorials add `hibernate.dialect: ...PostgreSQLDialect`. It is not needed: Hibernate detects PostgreSQL by itself, and a log warning tells you to remove it.

## 1.4 Run it

In IntelliJ, open `BoatIotBackendApplication` and click the green arrow next to `main`. Or in a terminal:

```bash
./mvnw spring-boot:run        # Windows PowerShell: .\mvnw spring-boot:run
```

**Success looks like:**

```
HikariPool-1 - Added connection ...       <- the database connection works
Tomcat started on port 8081
Started BoatIotBackendApplication in 3.2 seconds
```

Opening http://localhost:8081 shows a login page, because Spring Security is on the classpath. That is normal for now. Stop the app with the red square (or `Ctrl+C`).

| Error | Cause | Fix |
| --- | --- | --- |
| `Connection refused` to `localhost:5432` | the database is not running | open Docker Desktop and run `docker start sensorwatch-db` |
| `password authentication failed` | yml does not match the container | use the same user and password as in `docker run` |
| `Port 8081 was already in use` | another program uses it | stop it, or change `server.port` |
| `release version 25 not supported` | the IDE uses an older JDK | **File → Project Structure → Project → SDK** → choose JDK 25 |

## 1.5 Create the package folders

Under `com.gloriane.boatiotbackend`, create these packages (right-click → **New → Package**): `config`, `controller`, `dto`, `entity`, `exception`, `repository`, `service`. The `simulator` package comes in step 5.

**Commit:** `chore: initial Spring Boot project setup` on branch `feature/01-project-setup-data-model`.

---

# Step 2: Data model

**Goal:** Java classes that become database tables, plus a way to read and write them.

**Concepts**

- An **entity** is a Java class that represents a table. One object is one row.
- **JPA** is the standard for mapping Java objects to tables, and **Hibernate** is the library that does the work. With `ddl-auto: update`, Hibernate creates the tables for you when the app starts.
- A **repository** is an interface that gives you `save`, `findById`, `findAll` and `delete` without writing any SQL. Spring writes the implementation at runtime.
- An **enum** is a fixed list of allowed values, which prevents typos.

## 2.1 Enums (package `entity`)

Create each as a separate file (right-click the package → **New → Java Class → Enum**).

**`Role.java`**
```java
package com.gloriane.boatiotbackend.entity;

public enum Role {
    ADMIN,    // can read AND change data
    VIEWER    // can only read data
}
```

**`DeviceStatus.java`**
```java
package com.gloriane.boatiotbackend.entity;

public enum DeviceStatus {
    ONLINE,   // the simulator produces readings for online devices
    OFFLINE
}
```

**`Operator.java`**
```java
package com.gloriane.boatiotbackend.entity;

public enum Operator {
    GREATER_THAN,   // alert when value > threshold
    LESS_THAN       // alert when value < threshold
}
```

## 2.2 Entities (package `entity`)

**`Device.java`**: a sensor or machine being monitored.
```java
package com.gloriane.boatiotbackend.entity;

import jakarta.persistence.*;      // JPA annotations (Entity, Id, Column ...)
import lombok.*;                   // Getter, Setter, NoArgsConstructor

@Entity                                  // this class becomes the table "device"
@Getter @Setter @NoArgsConstructor       // Lombok writes getters, setters and an empty constructor (JPA needs it)
public class Device {

    @Id                                                    // the primary key
    @GeneratedValue(strategy = GenerationType.IDENTITY)    // the database numbers rows automatically: 1, 2, 3 ...
    private Long id;

    @Column(nullable = false)            // the column may not be empty
    private String name;

    private String type;                 // for example "temperature"

    @Enumerated(EnumType.STRING)         // store the text "ONLINE", not a number (safe if the enum order changes)
    private DeviceStatus status = DeviceStatus.ONLINE;   // new devices start online
}
```

**`Reading.java`**: one measurement from a device.
```java
package com.gloriane.boatiotbackend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Getter @Setter @NoArgsConstructor
public class Reading {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)   // many readings belong to ONE device; creates a device_id column
    private Device device;                                  // LAZY = only load the device when we actually use it

    @Column(nullable = false)
    private String metric;                // what was measured, e.g. "temperature" or "battery"

    @Column(nullable = false)
    private double value;                 // the measured number

    @Column(nullable = false)
    private Instant recordedAt = Instant.now();   // when it was recorded (set automatically)
}
```

**`AlertRule.java`**: a limit set for a device ("temperature must stay below 40").
```java
package com.gloriane.boatiotbackend.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter @Setter @NoArgsConstructor
public class AlertRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)   // a device can have many rules
    private Device device;

    @Column(nullable = false)
    private String metric;                // which measurement the rule watches

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Operator operator;            // GREATER_THAN or LESS_THAN

    private double threshold;             // the limit
}
```

**`Alert.java`**: a record that a rule was broken.
```java
package com.gloriane.boatiotbackend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Getter @Setter @NoArgsConstructor
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)   // which rule was broken
    private AlertRule rule;

    private double value;                                   // the reading that broke the rule

    private Instant triggeredAt = Instant.now();            // when it happened
}
```

**`AppUser.java`**: a person who can log in. It is named `AppUser` because `User` clashes with a Spring Security class.
```java
package com.gloriane.boatiotbackend.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "users")       // "user" is a reserved word in PostgreSQL, so the table is called "users"
@Getter @Setter @NoArgsConstructor
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)   // no two users may share a username
    private String username;

    @Column(nullable = false)
    private String password;                   // always stored as a BCrypt hash (step 4)

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;
}
```

## 2.3 Repositories (package `repository`)

Create each as an **Interface** (right-click → **New → Java Class → Interface**). `JpaRepository<Entity, IdType>` provides the standard database methods.

**`DeviceRepository.java`**
```java
package com.gloriane.boatiotbackend.repository;

import com.gloriane.boatiotbackend.entity.Device;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviceRepository extends JpaRepository<Device, Long> { }   // save, findById, findAll, delete ... for free
```

**`ReadingRepository.java`** (first version; it grows in step 5)
```java
package com.gloriane.boatiotbackend.repository;

import com.gloriane.boatiotbackend.entity.Reading;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ReadingRepository extends JpaRepository<Reading, Long> {
    // A "derived query": Spring reads the method NAME and writes the SQL:
    // find readings where device id = ?, ordered by recordedAt, newest first
    List<Reading> findByDeviceIdOrderByRecordedAtDesc(Long deviceId);
}
```

**`AlertRuleRepository.java`** (first version)
```java
package com.gloriane.boatiotbackend.repository;

import com.gloriane.boatiotbackend.entity.AlertRule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AlertRuleRepository extends JpaRepository<AlertRule, Long> {
    List<AlertRule> findByDeviceId(Long deviceId);   // all rules of one device
}
```

**`AlertRepository.java`** (first version: empty, the built-in methods are enough for now)
```java
package com.gloriane.boatiotbackend.repository;

import com.gloriane.boatiotbackend.entity.Alert;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertRepository extends JpaRepository<Alert, Long> { }
```

**`UserRepository.java`**
```java
package com.gloriane.boatiotbackend.repository;

import com.gloriane.boatiotbackend.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByUsername(String username);   // Optional = "maybe a user, maybe nobody"
}
```

## 2.4 Test it

1. Start the database (`docker ps`) and run the app.
2. Hibernate prints `create table ...` statements in the console (because of `show-sql: true`).
3. Look inside the database:

```bash
docker exec -it sensorwatch-db psql -U sensorwatch -d sensorwatch
```
```
\dt          -- lists the tables
\q           -- quit
```

You should see five tables: `alert`, `alert_rule`, `device`, `reading` and `users`.

| Error | Cause | Fix |
| --- | --- | --- |
| `Cannot resolve symbol 'jakarta'` | Maven has not imported | click **Reload** in the Maven tool window |
| red `@Getter` / `@Setter` | annotation processing is off | enable it (see step 1.1), then **Build → Rebuild Project** |
| `syntax error ... "user"` | table named `user` | keep `@Table(name = "users")` on `AppUser` |
| `Unable to determine Dialect` | database unreachable | start the container |

**Commit:** `feat: add entities and repositories`. Push, open a pull request, and merge `feature/01-project-setup-data-model`.

---

# Step 3: REST API

**Goal:** endpoints to create, read, update and delete devices, to add and list readings, and to manage alert rules, with validation and clean error messages.

**Concepts**

- A **REST controller** maps a URL and an HTTP method (`GET`, `POST`, `PUT`, `DELETE`) to a Java method.
- A **service** holds the logic, so controllers stay thin.
- A **DTO** (Data Transfer Object) defines exactly what goes in and out of the API. We never send entities directly, so the database structure is not exposed and we control every field.
- **Validation** annotations such as `@NotBlank` reject bad input before it reaches your logic.
- **Dependency injection:** you never write `new DeviceService()`. You declare `private final DeviceService service;` and Lombok's `@RequiredArgsConstructor` creates a constructor that Spring uses to hand the object in.
- A **record** is a short, immutable Java class, ideal for DTOs.

## 3.1 DTOs (package `dto`)

Right-click the package → **New → Java Class → Record**.

**`DeviceRequest.java`**: what a client sends to create or update a device.
```java
package com.gloriane.boatiotbackend.dto;

import jakarta.validation.constraints.NotBlank;

public record DeviceRequest(
        @NotBlank(message = "name is required") String name,   // rejects null, "" and "   "
        String type) { }
```

**`DeviceResponse.java`**: what the API returns for a device.
```java
package com.gloriane.boatiotbackend.dto;

import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.entity.DeviceStatus;

public record DeviceResponse(Long id, String name, String type, DeviceStatus status) {
    public static DeviceResponse from(Device d) {                    // converts an entity into a response
        return new DeviceResponse(d.getId(), d.getName(), d.getType(), d.getStatus());
    }
}
```

**`ReadingRequest.java`**
```java
package com.gloriane.boatiotbackend.dto;

import jakarta.validation.constraints.NotBlank;

public record ReadingRequest(
        @NotBlank(message = "metric is required") String metric,
        double value) { }
```

**`ReadingResponse.java`**
```java
package com.gloriane.boatiotbackend.dto;

import com.gloriane.boatiotbackend.entity.Reading;
import java.time.Instant;

public record ReadingResponse(Long id, String metric, double value, Instant recordedAt) {
    public static ReadingResponse from(Reading r) {
        return new ReadingResponse(r.getId(), r.getMetric(), r.getValue(), r.getRecordedAt());
    }
}
```

**`AlertRuleRequest.java`**
```java
package com.gloriane.boatiotbackend.dto;

import com.gloriane.boatiotbackend.entity.Operator;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AlertRuleRequest(
        @NotBlank(message = "metric is required") String metric,
        @NotNull(message = "operator is required") Operator operator,   // must be GREATER_THAN or LESS_THAN
        double threshold) { }
```

**`AlertRuleResponse.java`**
```java
package com.gloriane.boatiotbackend.dto;

import com.gloriane.boatiotbackend.entity.AlertRule;
import com.gloriane.boatiotbackend.entity.Operator;

public record AlertRuleResponse(Long id, Long deviceId, String metric, Operator operator, double threshold) {
    public static AlertRuleResponse from(AlertRule r) {
        return new AlertRuleResponse(r.getId(), r.getDevice().getId(), r.getMetric(), r.getOperator(), r.getThreshold());
    }
}
```

## 3.2 Error handling (package `exception`)

**`ResourceNotFoundException.java`**: thrown when something does not exist.
```java
package com.gloriane.boatiotbackend.exception;

public class ResourceNotFoundException extends RuntimeException {   // RuntimeException = no "throws" clutter
    public ResourceNotFoundException(String message) {
        super(message);                                              // the message the client will see
    }
}
```

**`GlobalExceptionHandler.java`** (first version): catches exceptions from any controller and returns clean JSON with the right status code.
```java
package com.gloriane.boatiotbackend.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice      // applies to ALL controllers
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)    // when this exception is thrown ...
    public ResponseEntity<Map<String, String>> notFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)                 // ... answer 404
                .body(Map.of("error", ex.getMessage()));                   // {"error": "Device 99 not found"}
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)   // thrown when @Valid fails
    public ResponseEntity<Map<String, String>> invalid(MethodArgumentNotValidException ex) {
        Map<String, String> errors = ex.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(f -> f.getField(), f -> f.getDefaultMessage(), (a, b) -> a));
        return ResponseEntity.badRequest().body(errors);                   // 400 {"name": "name is required"}
    }
}
```

## 3.3 Services (package `service`)

**`DeviceService.java`** (first version)
```java
package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.DeviceRequest;
import com.gloriane.boatiotbackend.dto.DeviceResponse;
import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.exception.ResourceNotFoundException;
import com.gloriane.boatiotbackend.repository.DeviceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service                      // Spring creates one instance and keeps it ready
@RequiredArgsConstructor      // Lombok writes a constructor for every "final" field
public class DeviceService {

    private final DeviceRepository devices;     // Spring injects this through the generated constructor

    public List<DeviceResponse> findAll() {
        return devices.findAll().stream().map(DeviceResponse::from).toList();   // entities → responses
    }

    public DeviceResponse findById(Long id) {
        return DeviceResponse.from(getOrThrow(id));
    }

    public DeviceResponse create(DeviceRequest req) {
        Device d = new Device();
        d.setName(req.name());
        d.setType(req.type());
        return DeviceResponse.from(devices.save(d));       // save() inserts the row and returns it with its new id
    }

    public DeviceResponse update(Long id, DeviceRequest req) {
        Device d = getOrThrow(id);
        d.setName(req.name());
        d.setType(req.type());
        return DeviceResponse.from(devices.save(d));       // save() on an existing id updates the row
    }

    public void delete(Long id) {
        devices.delete(getOrThrow(id));                    // NOTE: breaks if the device has readings (fixed in step 5)
    }

    private Device getOrThrow(Long id) {                   // helper: find it, or throw the 404 exception
        return devices.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Device " + id + " not found"));
    }
}
```

**`ReadingService.java`** (first version)
```java
package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.ReadingRequest;
import com.gloriane.boatiotbackend.dto.ReadingResponse;
import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.entity.Reading;
import com.gloriane.boatiotbackend.exception.ResourceNotFoundException;
import com.gloriane.boatiotbackend.repository.DeviceRepository;
import com.gloriane.boatiotbackend.repository.ReadingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ReadingService {

    private final ReadingRepository readings;
    private final DeviceRepository devices;

    public List<ReadingResponse> history(Long deviceId) {
        if (!devices.existsById(deviceId)) {                       // make sure the device exists first
            throw new ResourceNotFoundException("Device " + deviceId + " not found");
        }
        return readings.findByDeviceIdOrderByRecordedAtDesc(deviceId)
                .stream().map(ReadingResponse::from).toList();
    }

    public ReadingResponse add(Long deviceId, ReadingRequest req) {
        Device device = devices.findById(deviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Device " + deviceId + " not found"));
        Reading r = new Reading();
        r.setDevice(device);
        r.setMetric(req.metric());
        r.setValue(req.value());
        return ReadingResponse.from(readings.save(r));
    }
}
```

**`AlertRuleService.java`** (first version)
```java
package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.AlertRuleRequest;
import com.gloriane.boatiotbackend.dto.AlertRuleResponse;
import com.gloriane.boatiotbackend.entity.AlertRule;
import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.exception.ResourceNotFoundException;
import com.gloriane.boatiotbackend.repository.AlertRuleRepository;
import com.gloriane.boatiotbackend.repository.DeviceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AlertRuleService {

    private final AlertRuleRepository rules;
    private final DeviceRepository devices;

    public List<AlertRuleResponse> findByDevice(Long deviceId) {
        return rules.findByDeviceId(deviceId).stream().map(AlertRuleResponse::from).toList();
    }

    public AlertRuleResponse create(Long deviceId, AlertRuleRequest req) {
        Device device = devices.findById(deviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Device " + deviceId + " not found"));
        AlertRule rule = new AlertRule();
        rule.setDevice(device);
        rule.setMetric(req.metric());
        rule.setOperator(req.operator());
        rule.setThreshold(req.threshold());
        return AlertRuleResponse.from(rules.save(rule));
    }

    public void delete(Long ruleId) {
        AlertRule rule = rules.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("Rule " + ruleId + " not found"));
        rules.delete(rule);          // NOTE: breaks if alerts reference this rule (fixed in step 5)
    }
}
```

## 3.4 Controllers (package `controller`)

**`DeviceController.java`**
```java
package com.gloriane.boatiotbackend.controller;

import com.gloriane.boatiotbackend.dto.DeviceRequest;
import com.gloriane.boatiotbackend.dto.DeviceResponse;
import com.gloriane.boatiotbackend.service.DeviceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController                        // this class answers HTTP requests and returns JSON
@RequestMapping("/api/devices")        // every URL in this class starts with /api/devices
@RequiredArgsConstructor
public class DeviceController {

    private final DeviceService service;

    @GetMapping                                        // GET /api/devices
    public List<DeviceResponse> all() {
        return service.findAll();
    }

    @GetMapping("/{id}")                               // GET /api/devices/5   ({id} becomes the parameter)
    public DeviceResponse one(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping                                       // POST /api/devices
    @ResponseStatus(HttpStatus.CREATED)                // answer 201 instead of 200
    public DeviceResponse create(@Valid @RequestBody DeviceRequest req) {   // JSON body → object, then validate
        return service.create(req);
    }

    @PutMapping("/{id}")                               // PUT /api/devices/5
    public DeviceResponse update(@PathVariable Long id, @Valid @RequestBody DeviceRequest req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")                            // DELETE /api/devices/5
    @ResponseStatus(HttpStatus.NO_CONTENT)             // 204: success, nothing to return
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
```

**`ReadingController.java`**
```java
package com.gloriane.boatiotbackend.controller;

import com.gloriane.boatiotbackend.dto.ReadingRequest;
import com.gloriane.boatiotbackend.dto.ReadingResponse;
import com.gloriane.boatiotbackend.service.ReadingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/devices/{deviceId}/readings")     // readings always belong to a device
@RequiredArgsConstructor
public class ReadingController {

    private final ReadingService service;

    @GetMapping                                          // GET /api/devices/1/readings
    public List<ReadingResponse> history(@PathVariable Long deviceId) {
        return service.history(deviceId);
    }

    @PostMapping                                         // POST /api/devices/1/readings
    @ResponseStatus(HttpStatus.CREATED)
    public ReadingResponse add(@PathVariable Long deviceId, @Valid @RequestBody ReadingRequest req) {
        return service.add(deviceId, req);
    }
}
```

**`AlertRuleController.java`**
```java
package com.gloriane.boatiotbackend.controller;

import com.gloriane.boatiotbackend.dto.AlertRuleRequest;
import com.gloriane.boatiotbackend.dto.AlertRuleResponse;
import com.gloriane.boatiotbackend.service.AlertRuleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")                                  // paths are written in full on each method
@RequiredArgsConstructor
public class AlertRuleController {

    private final AlertRuleService service;

    @GetMapping("/devices/{deviceId}/rules")             // GET /api/devices/1/rules
    public List<AlertRuleResponse> list(@PathVariable Long deviceId) {
        return service.findByDevice(deviceId);
    }

    @PostMapping("/devices/{deviceId}/rules")            // POST /api/devices/1/rules
    @ResponseStatus(HttpStatus.CREATED)
    public AlertRuleResponse create(@PathVariable Long deviceId, @Valid @RequestBody AlertRuleRequest req) {
        return service.create(deviceId, req);
    }

    @DeleteMapping("/rules/{ruleId}")                    // DELETE /api/rules/7
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long ruleId) {
        service.delete(ruleId);
    }
}
```

## 3.5 A temporary security configuration

Spring Security is on the classpath, so it blocks every request with 401. Until step 4 builds real login, open everything so you can test. Create **`config/SecurityConfig.java`**:

```java
package com.gloriane.boatiotbackend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration                       // a class that contains setup code
public class SecurityConfig {

    @Bean                            // the object returned here is managed by Spring
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())                              // switch off CSRF (not needed for a token API)
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());   // TEMPORARY: allow everything
        return http.build();
    }
}
```

## 3.6 Unit tests

A **unit test** checks one class alone. **Mockito** creates fake versions of the classes it depends on, so no database is needed. Create **`src/test/java/com/gloriane/boatiotbackend/service/DeviceServiceTest.java`**:

```java
package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.DeviceRequest;
import com.gloriane.boatiotbackend.dto.DeviceResponse;
import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.exception.ResourceNotFoundException;
import com.gloriane.boatiotbackend.repository.DeviceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)        // switches Mockito on for this test class
class DeviceServiceTest {

    @Mock DeviceRepository devices;        // a FAKE repository
    @InjectMocks DeviceService service;    // the REAL service, built with the fake inside

    private Device device(Long id, String name, String type) {      // helper to build test data
        Device d = new Device();
        d.setId(id);
        d.setName(name);
        d.setType(type);
        return d;
    }

    @Test
    void findAll_returnsAllDevices() {
        when(devices.findAll()).thenReturn(List.of(                  // "when the fake is asked, answer with this"
                device(1L, "Sensor A", "temperature"),
                device(2L, "Sensor B", "battery")));

        List<DeviceResponse> result = service.findAll();

        assertEquals(2, result.size());                               // assert = check the result
        assertEquals("Sensor A", result.get(0).name());
    }

    @Test
    void findById_whenExists_returnsDevice() {
        when(devices.findById(1L)).thenReturn(Optional.of(device(1L, "Sensor A", "temperature")));

        DeviceResponse result = service.findById(1L);

        assertEquals(1L, result.id());
        assertEquals("Sensor A", result.name());
    }

    @Test
    void findById_whenMissing_throwsNotFound() {
        when(devices.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.findById(99L));
    }

    @Test
    void create_savesDeviceAndReturnsIt() {
        when(devices.save(any(Device.class))).thenAnswer(inv -> {    // pretend the database gave it id 1
            Device d = inv.getArgument(0);
            d.setId(1L);
            return d;
        });

        DeviceResponse result = service.create(new DeviceRequest("Sensor A", "temperature"));

        assertEquals(1L, result.id());
        assertEquals("Sensor A", result.name());
        verify(devices).save(any(Device.class));                      // verify = check the fake was called
    }

    @Test
    void update_changesNameAndType() {
        when(devices.findById(1L)).thenReturn(Optional.of(device(1L, "Old name", "temperature")));
        when(devices.save(any(Device.class))).thenAnswer(inv -> inv.getArgument(0));

        DeviceResponse result = service.update(1L, new DeviceRequest("New name", "humidity"));

        assertEquals("New name", result.name());
        assertEquals("humidity", result.type());
    }

    @Test
    void update_whenMissing_throwsNotFound_andSavesNothing() {
        when(devices.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.update(99L, new DeviceRequest("Name", "type")));

        verify(devices, never()).save(any());
    }

    @Test
    void delete_whenExists_deletesTheDevice() {
        Device d = device(1L, "Sensor A", "temperature");
        when(devices.findById(1L)).thenReturn(Optional.of(d));

        service.delete(1L);

        verify(devices).delete(d);
    }

    @Test
    void delete_whenMissing_throwsNotFound_andDeletesNothing() {
        when(devices.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.delete(99L));

        verify(devices, never()).delete(any());
    }
}
```

Run it with `./mvnw test` (or right-click the class → **Run**). All 8 tests should be green.

## 3.7 Try it in Postman

Start the app (the database must be running). Use `http://localhost:8081`. For `POST` and `PUT`, set **Body → raw → JSON**.

| Request | Body | Expected |
| --- | --- | --- |
| `POST /api/devices` | `{"name":"Engine sensor","type":"temperature"}` | **201** with the new device and its `id` |
| `GET /api/devices` | none | **200** with a list |
| `GET /api/devices/1` | none | **200** |
| `PUT /api/devices/1` | `{"name":"Engine sensor 2","type":"temperature"}` | **200** with the new name |
| `POST /api/devices/1/readings` | `{"metric":"temperature","value":23.5}` | **201** |
| `GET /api/devices/1/readings` | none | **200** with the reading |
| `POST /api/devices/1/rules` | `{"metric":"temperature","operator":"GREATER_THAN","threshold":40}` | **201** |
| `GET /api/devices/999` | none | **404** `{"error":"Device 999 not found"}` |
| `POST /api/devices` | `{"name":""}` | **400** `{"name":"name is required"}` |

| Error | Cause | Fix |
| --- | --- | --- |
| **401** on everything | `SecurityConfig` missing | add it (section 3.5) and restart |
| **404** on every URL | wrong port or path | check the port in the Run window |
| **400** `JSON parse error` | bad JSON or missing header | body must be raw → JSON, quotes and commas in place |
| `Parameter 0 ... could not be found` | `@RequiredArgsConstructor` missing | add it and enable Lombok annotation processing |
| `NullPointerException` in a test | `@ExtendWith(MockitoExtension.class)` missing | add it to the test class |

**Commit** in small pieces, for example: `feat: add DTOs and exception handler`, `feat: add device service and controller`, `feat: add reading endpoints`, `feat: add alert rule endpoints`, `chore: add temporary open security config`, `test: add DeviceService unit tests`.

---

# Step 4: JWT security

**Goal:** real login. Users log in with a username and password, receive a token, and send it with every request. Admins can change data, viewers can only read it.

**Concepts**

- **JWT (JSON Web Token)** is a small signed text that works like a festival wristband. You show your ticket (username and password) once at the entrance, receive a wristband (the token), and from then on you just show the wristband.
- A JWT has three parts separated by dots: a header, a **payload** (username, role, expiry) and a **signature** made with your secret key. If anyone changes the payload, the signature no longer matches and the server rejects the token. The payload is encoded, **not encrypted**, so never put secrets in it.
- **BCrypt** is a one-way scrambler for passwords. Only the scrambled version (the hash) is stored, and a login compares hashes.
- A **filter** is a guard that looks at every request before it reaches a controller.
- **401 vs 403:** `401 Unauthorized` means "I do not know who you are" (no or invalid token). `403 Forbidden` means "I know who you are, but you are not allowed" (wrong role).

**How login and later requests work**

```
Login:    Client ─ POST /api/auth/login ─▶ AuthController ─▶ AuthService ─▶ UserRepository ─▶ database
                                                                 │
                                                                 └─▶ JwtService creates the token ─▶ back to the client

Later:    Client ─ GET /api/devices + "Authorization: Bearer <token>" ─▶ JwtAuthFilter (is the token valid? who is it?)
                                                                              │
                                                                       SecurityConfig (is this role allowed?)
                                                                              │
                                                                       DeviceController ─▶ DeviceService ─▶ database
```

## 4.1 Add the JWT library

In `pom.xml`, inside `<dependencies>`, add:

```xml
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-api</artifactId>          <!-- the API your code uses -->
    <version>0.12.6</version>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-impl</artifactId>         <!-- the implementation, needed only at runtime -->
    <version>0.12.6</version>
    <scope>runtime</scope>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-jackson</artifactId>      <!-- converts the token payload to and from JSON -->
    <version>0.12.6</version>
    <scope>runtime</scope>
</dependency>
```

Then click **Reload** in IntelliJ's Maven tool window.

## 4.2 JWT settings in `application.yml`

Add a new top-level section (same indentation as `spring:`):

```yaml
# [NEW – STEP 4]
app:
  jwt:
    secret: ${JWT_SECRET:demo-only-secret-change-me-in-production-0123456789}   # use the JWT_SECRET environment variable if set, otherwise this demo value
    expiration-ms: 3600000      # a token lives for one hour (in milliseconds)
```

The secret must be **at least 32 characters**, or the app fails at startup with `WeakKeyException`. Never commit a real secret to GitHub. To set your own, see the [Final configuration](#final-configuration-and-checklist).

## 4.3 `JwtService`: creates and checks tokens (package `service`)

```java
package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.entity.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtService {

    private final SecretKey key;          // the secret used to sign and verify tokens
    private final long expirationMs;      // how long a token lives

    public JwtService(@Value("${app.jwt.secret}") String secret,                 // read from application.yml
                      @Value("${app.jwt.expiration-ms}") long expirationMs) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));  // turn the text into a cryptographic key
        this.expirationMs = expirationMs;
    }

    public String generateToken(String username, Role role) {
        Date now = new Date();
        return Jwts.builder()
                .subject(username)                                    // who the token belongs to
                .claim("role", role.name())                           // extra data inside the token: "ADMIN" or "VIEWER"
                .issuedAt(now)                                        // when it was created
                .expiration(new Date(now.getTime() + expirationMs))   // when it stops working
                .signWith(key)                                        // stamp it with the secret (this makes it tamper-proof)
                .compact();                                           // produce the final text: xxxxx.yyyyy.zzzzz
    }

    public String extractUsername(String token) {
        return parse(token).getSubject();                             // read the username back out of a token
    }

    public boolean isValid(String token) {
        try {
            parse(token);                                             // throws if expired, forged or garbage
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    private Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build()                  // verifyWith(key) checks the signature
                .parseSignedClaims(token).getPayload();               // returns the data inside the token
    }
}
```

## 4.4 DTOs for login (package `dto`)

**`LoginRequest.java`**
```java
package com.gloriane.boatiotbackend.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "username is required") String username,
        @NotBlank(message = "password is required") String password) { }
```

**`LoginResponse.java`**
```java
package com.gloriane.boatiotbackend.dto;

import com.gloriane.boatiotbackend.entity.Role;

public record LoginResponse(String token, String username, Role role) { }   // what the client gets after logging in
```

## 4.5 `CustomUserDetailsService`: shows Spring Security how to find a user (package `service`)

```java
package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.entity.AppUser;
import com.gloriane.boatiotbackend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {   // Spring Security's rule for loading users

    private final UserRepository users;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        AppUser u = users.findByUsername(username)                       // look the user up in OUR database
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
        return User.withUsername(u.getUsername())                        // convert AppUser into Spring Security's own User class
                .password(u.getPassword())
                .roles(u.getRole().name())                               // "ADMIN" is stored internally as "ROLE_ADMIN"
                .build();
    }
}
```

## 4.6 `AuthService`: the login logic (package `service`)

```java
package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.LoginRequest;
import com.gloriane.boatiotbackend.dto.LoginResponse;
import com.gloriane.boatiotbackend.entity.AppUser;
import com.gloriane.boatiotbackend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;      // the BCrypt tool (provided by SecurityConfig below)
    private final JwtService jwt;

    public LoginResponse login(LoginRequest req) {
        AppUser user = users.findByUsername(req.username())                               // 1. find the user
                .filter(u -> encoder.matches(req.password(), u.getPassword()))            // 2. keep it only if the password matches the stored hash
                .orElseThrow(() -> new BadCredentialsException("Invalid username or password"));  // 3. otherwise fail
        // The same error for "unknown user" and "wrong password" is deliberate:
        // an attacker must not learn which usernames exist.
        return new LoginResponse(
                jwt.generateToken(user.getUsername(), user.getRole()),                    // create the token
                user.getUsername(),
                user.getRole());
    }
}
```

## 4.7 `AuthController` (package `controller`)

```java
package com.gloriane.boatiotbackend.controller;

import com.gloriane.boatiotbackend.dto.LoginRequest;
import com.gloriane.boatiotbackend.dto.LoginResponse;
import com.gloriane.boatiotbackend.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService service;

    @PostMapping("/login")                                    // POST /api/auth/login
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        return service.login(req);
    }
}
```

## 4.8 Return 401 for wrong credentials: update `GlobalExceptionHandler`

Add one import and one method. Everything else stays as in step 3.

```java
package com.gloriane.boatiotbackend.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;   // [NEW – STEP 4]
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, String>> notFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> invalid(MethodArgumentNotValidException ex) {
        Map<String, String> errors = ex.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(f -> f.getField(), f -> f.getDefaultMessage(), (a, b) -> a));
        return ResponseEntity.badRequest().body(errors);
    }

    // [NEW – STEP 4] wrong username or password → 401 with a clean message
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<Map<String, String>> badCredentials(BadCredentialsException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", ex.getMessage()));
    }
}
```

## 4.9 `JwtAuthFilter`: checks the token on every request (package `config`)

```java
package com.gloriane.boatiotbackend.config;

import com.gloriane.boatiotbackend.service.JwtService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component                                   // Spring creates it and registers it
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {      // "once per request" = runs exactly once for each request

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {

        String header = request.getHeader("Authorization");            // should look like: Bearer eyJhbGci...

        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);                         // cut off "Bearer " (7 characters)

            if (jwtService.isValid(token)
                    && SecurityContextHolder.getContext().getAuthentication() == null) {   // valid token, nobody logged in yet
                try {
                    UserDetails user = userDetailsService
                            .loadUserByUsername(jwtService.extractUsername(token));          // load the user named in the token
                    var auth = new UsernamePasswordAuthenticationToken(
                            user, null, user.getAuthorities());          // null = no password needed, the token already proved identity
                    auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(auth);   // tell Spring Security: "this request is made by <user>"
                } catch (UsernameNotFoundException ignored) {
                    // the user was deleted after the token was issued: treat the request as not logged in
                }
            }
        }
        chain.doFilter(request, response);       // pass the request on. If there was no valid token, SecurityConfig rejects it later
    }
}
```

## 4.10 `SecurityConfig`: the real rules (replace the whole file)

```java
package com.gloriane.boatiotbackend.config;

import lombok.RequiredArgsConstructor;                                          // [NEW – STEP 4]
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;                                     // [NEW – STEP 4]
import org.springframework.http.HttpStatus;                                     // [NEW – STEP 4]
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;          // [NEW – STEP 4]
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;        // [NEW – STEP 4]
import org.springframework.security.crypto.password.PasswordEncoder;            // [NEW – STEP 4]
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;    // [NEW – STEP 4]
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;   // [NEW – STEP 4]

@Configuration
@RequiredArgsConstructor                          // [NEW – STEP 4]
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;    // [NEW – STEP 4] our token-checking guard

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        // [OLD – STEP 3] temporary version: everything was open
        // http.csrf(csrf -> csrf.disable())
        //     .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        // return http.build();

        // [NEW – STEP 4] real rules
        http
            .csrf(csrf -> csrf.disable())                                                      // tokens in a header, not cookies, so CSRF protection is not needed
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))  // the server remembers nobody; every request must bring its token
            .exceptionHandling(e -> e.authenticationEntryPoint(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))                        // not logged in → 401 (otherwise Spring answers 403)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**").permitAll()                                   // login is open to everyone
                .requestMatchers(HttpMethod.GET, "/api/**").hasAnyRole("ADMIN", "VIEWER")      // reading: both roles
                .requestMatchers("/api/**").hasRole("ADMIN")                                   // POST, PUT, DELETE: admin only
                .anyRequest().authenticated())                                                 // everything else needs a login
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);       // run our token filter early
        return http.build();
    }

    // [NEW – STEP 4] the BCrypt tool used by AuthService and DataSeeder
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
```

> **Rule order matters.** Spring uses the **first rule that matches**: login first, then GET for both roles, then everything else for admins only.

## 4.11 `DataSeeder`: creates the demo users at startup (package `config`)

```java
package com.gloriane.boatiotbackend.config;

import com.gloriane.boatiotbackend.entity.AppUser;
import com.gloriane.boatiotbackend.entity.Role;
import com.gloriane.boatiotbackend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {      // run() is called once, right after the app starts

    private final UserRepository users;
    private final PasswordEncoder encoder;

    @Override
    public void run(String... args) {
        createIfMissing("admin", "admin123", Role.ADMIN);
        createIfMissing("viewer", "viewer123", Role.VIEWER);
    }

    private void createIfMissing(String username, String password, Role role) {
        if (users.findByUsername(username).isEmpty()) {      // avoids duplicates every time you restart
            AppUser u = new AppUser();
            u.setUsername(username);
            u.setPassword(encoder.encode(password));         // store the BCrypt hash, never "admin123" itself
            u.setRole(role);
            users.save(u);
        }
    }
}
```

> These accounts are for **local development only**. Before any real deployment, remove the seeder or change the passwords.

## 4.12 Unit tests

**`JwtServiceTest.java`**: no Spring and no mocks, we create the service by hand.
```java
package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.entity.Role;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private static final String SECRET = "test-secret-test-secret-test-secret-123";   // 32+ characters

    private final JwtService jwt = new JwtService(SECRET, 60_000);                    // tokens live 60 seconds in tests

    @Test
    void generatedToken_isValid_andContainsUsername() {
        String token = jwt.generateToken("anna", Role.ADMIN);

        assertTrue(jwt.isValid(token));
        assertEquals("anna", jwt.extractUsername(token));
    }

    @Test
    void tokenSignedWithOtherSecret_isInvalid() {
        JwtService other = new JwtService("another-secret-another-secret-another-1", 60_000);

        assertFalse(jwt.isValid(other.generateToken("anna", Role.ADMIN)));            // a forged token is rejected
    }

    @Test
    void expiredToken_isInvalid() {
        JwtService expired = new JwtService(SECRET, -1_000);                          // already expired when created

        assertFalse(jwt.isValid(expired.generateToken("anna", Role.ADMIN)));
    }

    @Test
    void garbage_isInvalid() {
        assertFalse(jwt.isValid("not-a-token"));
    }
}
```

**`AuthServiceTest.java`**: uses fakes for the repository, the encoder and the JWT service.
```java
package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.LoginRequest;
import com.gloriane.boatiotbackend.dto.LoginResponse;
import com.gloriane.boatiotbackend.entity.AppUser;
import com.gloriane.boatiotbackend.entity.Role;
import com.gloriane.boatiotbackend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository users;
    @Mock PasswordEncoder encoder;
    @Mock JwtService jwt;
    @InjectMocks AuthService service;

    private AppUser admin() {
        AppUser u = new AppUser();
        u.setUsername("admin");
        u.setPassword("hashed");
        u.setRole(Role.ADMIN);
        return u;
    }

    @Test
    void login_withCorrectPassword_returnsToken() {
        when(users.findByUsername("admin")).thenReturn(Optional.of(admin()));
        when(encoder.matches("admin123", "hashed")).thenReturn(true);
        when(jwt.generateToken("admin", Role.ADMIN)).thenReturn("token-123");

        LoginResponse result = service.login(new LoginRequest("admin", "admin123"));

        assertEquals("token-123", result.token());
        assertEquals("admin", result.username());
        assertEquals(Role.ADMIN, result.role());
    }

    @Test
    void login_withWrongPassword_throwsBadCredentials() {
        when(users.findByUsername("admin")).thenReturn(Optional.of(admin()));
        when(encoder.matches("wrong", "hashed")).thenReturn(false);

        assertThrows(BadCredentialsException.class,
                () -> service.login(new LoginRequest("admin", "wrong")));
    }

    @Test
    void login_withUnknownUser_throwsBadCredentials() {
        when(users.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThrows(BadCredentialsException.class,
                () -> service.login(new LoginRequest("ghost", "x")));
    }
}
```

## 4.13 Try it in Postman

**Set up a collection once** (it saves a lot of pasting):

1. Create a collection called `SensorWatch`.
2. In its **Variables** tab add `baseUrl` = `http://localhost:8081`, `token` (empty) and `deviceId` (empty).
3. In its **Authorization** tab choose **Bearer Token** and enter `{{token}}`. Requests set to *Inherit auth from parent* now send it automatically.
4. Create a request `Login admin`: `POST {{baseUrl}}/api/auth/login`, **Authorization → No Auth**, body `{"username":"admin","password":"admin123"}`. In its **Scripts → Post-response** tab put:
   ```javascript
   pm.collectionVariables.set("token", pm.response.json().token);
   ```
5. In `Create device`, put this post-response script so `{{deviceId}}` fills itself:
   ```javascript
   pm.collectionVariables.set("deviceId", pm.response.json().id);
   ```

**Checks**

| # | Request | Expected |
| --- | --- | --- |
| 1 | `GET /api/devices` with no token | **401** |
| 2 | `POST /api/auth/login` as `admin` | **200** with a `token` |
| 3 | `GET /api/devices` with the admin token | **200** |
| 4 | `POST /api/devices` with the admin token | **201** |
| 5 | login as `viewer` / `viewer123`, then `GET /api/devices` | **200** |
| 6 | `POST /api/devices` with the viewer token | **403** |
| 7 | login with a wrong password | **401** `Invalid username or password` |
| 8 | `GET /api/devices` with the token `Bearer abc123` | **401** |

Tokens expire after one hour. When you start getting 401 again, send `Login admin` once more. You can paste a token into **jwt.io** to see what it contains, which also shows why secrets never belong inside.

| Error | Cause | Fix |
| --- | --- | --- |
| `WeakKeyException` at startup | secret shorter than 32 characters | use a longer secret |
| `Could not resolve placeholder 'app.jwt.secret'` | wrong YAML indentation | `app:` must be at the top level |
| login returns 401 for the right password | seeder did not run | check `DataSeeder` exists; run `SELECT username, role FROM users;` |
| everything is 403 instead of 401 | entry point missing | check `exceptionHandling` in `SecurityConfig` |
| 401 even with a valid token | header typed wrongly | it must be `Authorization: Bearer <token>` with a space |
| red `JwtAuthFilter` in `SecurityConfig` | file missing, in the wrong package, or renamed | file and class names must match exactly and live in `config` |

**Commit** in small pieces: `chore: add JWT settings`, `feat: add JwtService with unit tests`, `feat: add login endpoint`, `feat: add JWT filter and role-based access rules`, `feat: seed demo admin and viewer users`, `test: add AuthService unit tests`. Check `git status` before the push: `JwtAuthFilter.java` and the new `SecurityConfig.java` must be included.

---

# Step 5: Simulator and alert engine

**Goal:** the app produces its own data and raises alarms. A **simulator** creates temperature and battery readings every 5 seconds. An **alert engine** checks every reading against the device's rules and saves an alert when a limit is crossed.

**Concepts**

- **Scheduling:** `@Scheduled` runs a method again and again on a timer. It only works if scheduling is switched on with `@EnableScheduling`.
- **One entry point:** every reading, whether it comes from the API or the simulator, goes through one method, `ReadingService.record(...)`, so both behave identically.
- **Cooldown:** without it, a reading that stays above the limit would raise an alert every 5 seconds. We allow at most one alert per rule per 60 seconds.
- **Transaction (`@Transactional`):** keeps the database session open for the whole method. Relations loaded as `LAZY` (like `rule.getDevice()`) can only be read while a session is open, otherwise you get `LazyInitializationException`.
- **Foreign keys:** a reading, a rule or an alert points to its parent. A parent cannot be deleted while children still point to it, so we delete **children first, then the parent**.
- **`@ConditionalOnProperty`** creates a class only if a setting says so, which lets us switch the simulator off.

## 5.1 Settings in `application.yml`

Extend the `app:` section (same indentation as `jwt:`):

```yaml
app:
  jwt:
    secret: ${JWT_SECRET:demo-only-secret-change-me-in-production-0123456789}
    expiration-ms: 3600000
  # [NEW – STEP 5]
  simulator:
    enabled: ${SIMULATOR_ENABLED:true}    # set SIMULATOR_ENABLED=false to switch the simulator off
    interval-ms: 5000                     # one run every 5 seconds
  alerts:
    cooldown-seconds: 60                  # minimum time between alerts from the same rule
```

## 5.2 `SchedulingConfig` (package `config`)

```java
package com.gloriane.boatiotbackend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling       // without this, @Scheduled methods are silently ignored
public class SchedulingConfig { }
```

## 5.3 Extend the repositories (package `repository`)

Replace each file. The old methods stay; new ones are tagged.

**`ReadingRepository.java`**
```java
package com.gloriane.boatiotbackend.repository;

import com.gloriane.boatiotbackend.entity.Reading;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;       // [NEW – STEP 5]
import org.springframework.data.jpa.repository.Query;           // [NEW – STEP 5]
import org.springframework.data.repository.query.Param;         // [NEW – STEP 5]

import java.util.List;

public interface ReadingRepository extends JpaRepository<Reading, Long> {

    // [OLD – STEP 2] returned ALL readings, which grows forever now that the simulator adds data
    // List<Reading> findByDeviceIdOrderByRecordedAtDesc(Long deviceId);

    // [NEW – STEP 5] "Top100" = only the newest 100 (the method name is the query)
    List<Reading> findTop100ByDeviceIdOrderByRecordedAtDesc(Long deviceId);

    // [NEW – STEP 5] used when a device is deleted: remove its readings first
    @Modifying                                                       // this query changes data
    @Query("delete from Reading r where r.device.id = :deviceId")    // JPQL, like SQL but with class names
    void deleteAllForDevice(@Param("deviceId") Long deviceId);
}
```

**`AlertRuleRepository.java`**
```java
package com.gloriane.boatiotbackend.repository;

import com.gloriane.boatiotbackend.entity.AlertRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;       // [NEW – STEP 5]
import org.springframework.data.jpa.repository.Query;           // [NEW – STEP 5]
import org.springframework.data.repository.query.Param;         // [NEW – STEP 5]

import java.util.List;

public interface AlertRuleRepository extends JpaRepository<AlertRule, Long> {

    List<AlertRule> findByDeviceId(Long deviceId);               // unchanged from step 2

    // [NEW – STEP 5]
    @Modifying
    @Query("delete from AlertRule r where r.device.id = :deviceId")
    void deleteAllForDevice(@Param("deviceId") Long deviceId);
}
```

**`AlertRepository.java`**
```java
package com.gloriane.boatiotbackend.repository;

import com.gloriane.boatiotbackend.entity.Alert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;       // [NEW – STEP 5]
import org.springframework.data.jpa.repository.Query;           // [NEW – STEP 5]
import org.springframework.data.repository.query.Param;         // [NEW – STEP 5]

import java.time.Instant;                                        // [NEW – STEP 5]
import java.util.List;                                           // [NEW – STEP 5]

// [OLD – STEP 2] the interface was empty:
// public interface AlertRepository extends JpaRepository<Alert, Long> { }

public interface AlertRepository extends JpaRepository<Alert, Long> {

    // [NEW – STEP 5] the cooldown check: "did this rule already fire after this moment?"
    boolean existsByRuleIdAndTriggeredAtAfter(Long ruleId, Instant since);

    // [NEW – STEP 5] the 50 newest alerts
    List<Alert> findTop50ByOrderByTriggeredAtDesc();

    // [NEW – STEP 5] delete the alerts of one rule (used when a rule is deleted)
    @Modifying
    @Query("delete from Alert a where a.rule.id = :ruleId")
    void deleteAllForRule(@Param("ruleId") Long ruleId);

    // [NEW – STEP 5] delete all alerts of all rules of one device (used when a device is deleted)
    @Modifying
    @Query("delete from Alert a where a.rule.id in "
         + "(select r.id from AlertRule r where r.device.id = :deviceId)")
    void deleteAllForDevice(@Param("deviceId") Long deviceId);
}
```

## 5.4 `AlertResponse` (package `dto`)

```java
package com.gloriane.boatiotbackend.dto;

import com.gloriane.boatiotbackend.entity.Alert;
import com.gloriane.boatiotbackend.entity.AlertRule;
import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.entity.Operator;

import java.time.Instant;

public record AlertResponse(
        Long id,
        Long deviceId,
        String deviceName,
        String metric,
        Operator operator,
        double threshold,
        double value,
        Instant triggeredAt) {

    public static AlertResponse from(Alert a) {
        AlertRule r = a.getRule();          // reading r.getDevice() needs an open database session (see @Transactional)
        Device d = r.getDevice();
        return new AlertResponse(a.getId(), d.getId(), d.getName(),
                r.getMetric(), r.getOperator(), r.getThreshold(),
                a.getValue(), a.getTriggeredAt());
    }
}
```

## 5.5 `AlertEngine` (package `service`)

```java
package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.AlertResponse;
import com.gloriane.boatiotbackend.entity.Alert;
import com.gloriane.boatiotbackend.entity.AlertRule;
import com.gloriane.boatiotbackend.entity.Reading;
import com.gloriane.boatiotbackend.repository.AlertRepository;
import com.gloriane.boatiotbackend.repository.AlertRuleRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class AlertEngine {

    private final AlertRuleRepository rules;
    private final AlertRepository alerts;
    private final long cooldownSeconds;

    // We write this constructor by hand (not Lombok) because one parameter comes from application.yml
    public AlertEngine(AlertRuleRepository rules,
                       AlertRepository alerts,
                       @Value("${app.alerts.cooldown-seconds:60}") long cooldownSeconds) {   // ":60" = default if the setting is missing
        this.rules = rules;
        this.alerts = alerts;
        this.cooldownSeconds = cooldownSeconds;
    }

    // @Transactional keeps the database session open, so AlertResponse.from() can read lazy fields
    @Transactional
    public List<AlertResponse> evaluate(Reading reading) {
        List<AlertResponse> triggered = new ArrayList<>();

        for (AlertRule rule : rules.findByDeviceId(reading.getDevice().getId())) {        // every rule of this device
            if (!rule.getMetric().equalsIgnoreCase(reading.getMetric())) continue;        // rule is about another metric: skip
            if (!isViolated(rule, reading.getValue())) continue;                          // value is within the limit: skip

            Instant since = Instant.now().minusSeconds(cooldownSeconds);
            if (alerts.existsByRuleIdAndTriggeredAtAfter(rule.getId(), since)) continue;  // fired recently: skip (cooldown)

            Alert alert = new Alert();                                                    // limit crossed: create the alert
            alert.setRule(rule);
            alert.setValue(reading.getValue());
            triggered.add(AlertResponse.from(alerts.save(alert)));
        }
        return triggered;                                                                 // the new alerts (step 6 publishes them)
    }

    private boolean isViolated(AlertRule rule, double value) {
        return switch (rule.getOperator()) {                                              // a switch that returns a value
            case GREATER_THAN -> value > rule.getThreshold();
            case LESS_THAN -> value < rule.getThreshold();
        };
    }
}
```

## 5.6 `ReadingService`: send every reading through the engine (replace the file)

```java
package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.ReadingRequest;
import com.gloriane.boatiotbackend.dto.ReadingResponse;
import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.entity.Reading;
import com.gloriane.boatiotbackend.exception.ResourceNotFoundException;
import com.gloriane.boatiotbackend.repository.DeviceRepository;
import com.gloriane.boatiotbackend.repository.ReadingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ReadingService {

    private final ReadingRepository readings;
    private final DeviceRepository devices;
    private final AlertEngine alertEngine;                  // [NEW – STEP 5]

    public List<ReadingResponse> history(Long deviceId) {
        if (!devices.existsById(deviceId)) {
            throw new ResourceNotFoundException("Device " + deviceId + " not found");
        }
        // [OLD – STEP 3]
        // return readings.findByDeviceIdOrderByRecordedAtDesc(deviceId)
        //         .stream().map(ReadingResponse::from).toList();

        // [NEW – STEP 5] only the newest 100 readings
        return readings.findTop100ByDeviceIdOrderByRecordedAtDesc(deviceId)
                .stream().map(ReadingResponse::from).toList();
    }

    public ReadingResponse add(Long deviceId, ReadingRequest req) {
        Device device = devices.findById(deviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Device " + deviceId + " not found"));

        // [OLD – STEP 3] the reading was built and saved right here
        // Reading r = new Reading();
        // r.setDevice(device);
        // r.setMetric(req.metric());
        // r.setValue(req.value());
        // return ReadingResponse.from(readings.save(r));

        // [NEW – STEP 5] hand over to the single entry point below
        return record(device, req.metric(), req.value());
    }

    // [NEW – STEP 5] ONE entry point for new readings, used by the API and by the simulator
    public ReadingResponse record(Device device, String metric, double value) {
        Reading r = new Reading();
        r.setDevice(device);
        r.setMetric(metric);
        r.setValue(value);
        Reading saved = readings.save(r);          // 1. save it

        alertEngine.evaluate(saved);               // 2. check the rules (step 6 will also publish the results over WebSocket)

        return ReadingResponse.from(saved);
    }
}
```

## 5.7 `SensorSimulator` (new package `simulator`)

Create the package `simulator`, then:

```java
package com.gloriane.boatiotbackend.simulator;

import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.entity.DeviceStatus;
import com.gloriane.boatiotbackend.repository.DeviceRepository;
import com.gloriane.boatiotbackend.service.ReadingService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
// Only created when app.simulator.enabled is true (the default). Tests can switch it off.
@ConditionalOnProperty(name = "app.simulator.enabled", havingValue = "true", matchIfMissing = true)
public class SensorSimulator {

    private final DeviceRepository devices;
    private final ReadingService readings;

    private final Random random = new Random();
    private final Map<String, Double> state = new ConcurrentHashMap<>();   // remembers each device's last value

    // Runs repeatedly, waiting 5 seconds after each run finishes (the value comes from application.yml)
    @Scheduled(fixedDelayString = "${app.simulator.interval-ms:5000}")
    public void generate() {
        for (Device device : devices.findAll()) {
            if (device.getStatus() != DeviceStatus.ONLINE) continue;        // offline devices send nothing
            readings.record(device, "temperature", nextTemperature(device.getId()));
            readings.record(device, "battery", nextBattery(device.getId()));
        }
    }

    // Temperature drifts gently between 15 and 50, like a real sensor
    private double nextTemperature(Long deviceId) {
        String key = "temp:" + deviceId;
        double current = state.getOrDefault(key, 20 + random.nextDouble() * 10);       // first time: start at 20 to 30
        double next = Math.max(15, Math.min(50, current + (random.nextDouble() - 0.5) * 3));   // move by at most ±1.5, stay in 15..50
        state.put(key, next);
        return round(next);
    }

    // Battery drains slowly and "recharges" to 100 when it gets low
    private double nextBattery(Long deviceId) {
        String key = "bat:" + deviceId;
        double next = state.getOrDefault(key, 100.0) - 0.2;
        if (next < 10) next = 100;
        state.put(key, next);
        return round(next);
    }

    private double round(double v) {
        return Math.round(v * 10) / 10.0;        // one decimal place
    }
}
```

## 5.8 An endpoint to list alerts

**`service/AlertService.java`**
```java
package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.AlertResponse;
import com.gloriane.boatiotbackend.repository.AlertRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AlertService {

    private final AlertRepository alerts;

    @Transactional(readOnly = true)        // keeps the session open so lazy fields can be read; "readOnly" = no changes
    public List<AlertResponse> latest() {
        return alerts.findTop50ByOrderByTriggeredAtDesc()
                .stream().map(AlertResponse::from).toList();
    }
}
```

**`controller/AlertController.java`**
```java
package com.gloriane.boatiotbackend.controller;

import com.gloriane.boatiotbackend.dto.AlertResponse;
import com.gloriane.boatiotbackend.service.AlertService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
public class AlertController {

    private final AlertService service;

    @GetMapping                              // GET /api/alerts (ADMIN and VIEWER, thanks to SecurityConfig)
    public List<AlertResponse> latest() {
        return service.latest();
    }
}
```

## 5.9 Fix the deletes

Now that readings, rules and alerts pile up on their own, deleting a device or a rule would fail with a foreign-key error. Delete the children first.

**`DeviceService.java`** (the other methods are unchanged from step 3)
```java
package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.DeviceRequest;
import com.gloriane.boatiotbackend.dto.DeviceResponse;
import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.exception.ResourceNotFoundException;
import com.gloriane.boatiotbackend.repository.AlertRepository;        // [NEW – STEP 5]
import com.gloriane.boatiotbackend.repository.AlertRuleRepository;    // [NEW – STEP 5]
import com.gloriane.boatiotbackend.repository.DeviceRepository;
import com.gloriane.boatiotbackend.repository.ReadingRepository;      // [NEW – STEP 5]
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;      // [NEW – STEP 5]

import java.util.List;

@Service
@RequiredArgsConstructor
public class DeviceService {

    private final DeviceRepository devices;
    private final ReadingRepository readings;       // [NEW – STEP 5]
    private final AlertRuleRepository rules;        // [NEW – STEP 5]
    private final AlertRepository alerts;           // [NEW – STEP 5]

    // findAll, findById, create and update: unchanged from step 3

    // [OLD – STEP 3]
    // public void delete(Long id) {
    //     devices.delete(getOrThrow(id));
    // }

    // [NEW – STEP 5] children first, then the parent, all in ONE transaction (all succeed or none)
    @Transactional
    public void delete(Long id) {
        Device d = getOrThrow(id);
        alerts.deleteAllForDevice(id);      // alerts point to rules, so they go first
        rules.deleteAllForDevice(id);       // then the rules
        readings.deleteAllForDevice(id);    // then the readings
        devices.delete(d);                  // finally the device itself
    }

    // getOrThrow: unchanged from step 3
}
```

**`AlertRuleService.java`** (only the changed parts are shown)
```java
// [NEW – STEP 5] extra imports
import com.gloriane.boatiotbackend.repository.AlertRepository;
import org.springframework.transaction.annotation.Transactional;

// ... inside the class:
    private final AlertRuleRepository rules;
    private final DeviceRepository devices;
    private final AlertRepository alerts;       // [NEW – STEP 5]

    // [OLD – STEP 3]
    // public void delete(Long ruleId) {
    //     AlertRule rule = rules.findById(ruleId)
    //             .orElseThrow(() -> new ResourceNotFoundException("Rule " + ruleId + " not found"));
    //     rules.delete(rule);
    // }

    // [NEW – STEP 5] delete the rule's alerts first
    @Transactional
    public void delete(Long ruleId) {
        AlertRule rule = rules.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("Rule " + ruleId + " not found"));
        alerts.deleteAllForRule(ruleId);
        rules.delete(rule);
    }
```

## 5.10 Unit tests

**`AlertEngineTest.java`**: the most important test class in the project, because it holds the core rules.
```java
package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.AlertResponse;
import com.gloriane.boatiotbackend.entity.Alert;
import com.gloriane.boatiotbackend.entity.AlertRule;
import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.entity.Operator;
import com.gloriane.boatiotbackend.entity.Reading;
import com.gloriane.boatiotbackend.repository.AlertRepository;
import com.gloriane.boatiotbackend.repository.AlertRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlertEngineTest {

    @Mock AlertRuleRepository rules;
    @Mock AlertRepository alerts;

    AlertEngine engine;

    @BeforeEach                                   // runs before every test
    void setUp() {
        engine = new AlertEngine(rules, alerts, 60);      // built by hand because of the cooldown parameter
    }

    private Device device() {
        Device d = new Device();
        d.setId(1L);
        d.setName("Engine sensor");
        return d;
    }

    private AlertRule rule(Device d, String metric, Operator op, double threshold) {
        AlertRule r = new AlertRule();
        r.setId(10L);
        r.setDevice(d);
        r.setMetric(metric);
        r.setOperator(op);
        r.setThreshold(threshold);
        return r;
    }

    private Reading reading(Device d, String metric, double value) {
        Reading r = new Reading();
        r.setDevice(d);
        r.setMetric(metric);
        r.setValue(value);
        return r;
    }

    @Test
    void createsAlert_whenValueAboveThreshold() {
        Device d = device();
        when(rules.findByDeviceId(1L))
                .thenReturn(List.of(rule(d, "temperature", Operator.GREATER_THAN, 40)));
        when(alerts.existsByRuleIdAndTriggeredAtAfter(eq(10L), any(Instant.class))).thenReturn(false);
        when(alerts.save(any(Alert.class))).thenAnswer(inv -> inv.getArgument(0));

        List<AlertResponse> result = engine.evaluate(reading(d, "temperature", 45));

        assertEquals(1, result.size());
        assertEquals(45, result.get(0).value());
        verify(alerts).save(any(Alert.class));
    }

    @Test
    void createsAlert_whenValueBelowThreshold_withLessThanRule() {
        Device d = device();
        when(rules.findByDeviceId(1L))
                .thenReturn(List.of(rule(d, "battery", Operator.LESS_THAN, 20)));
        when(alerts.existsByRuleIdAndTriggeredAtAfter(eq(10L), any(Instant.class))).thenReturn(false);
        when(alerts.save(any(Alert.class))).thenAnswer(inv -> inv.getArgument(0));

        assertEquals(1, engine.evaluate(reading(d, "battery", 12)).size());
    }

    @Test
    void noAlert_whenValueWithinLimit() {
        Device d = device();
        when(rules.findByDeviceId(1L))
                .thenReturn(List.of(rule(d, "temperature", Operator.GREATER_THAN, 40)));

        assertTrue(engine.evaluate(reading(d, "temperature", 30)).isEmpty());
        verify(alerts, never()).save(any());
    }

    @Test
    void noAlert_whenRuleIsForAnotherMetric() {
        Device d = device();
        when(rules.findByDeviceId(1L))
                .thenReturn(List.of(rule(d, "battery", Operator.LESS_THAN, 20)));

        assertTrue(engine.evaluate(reading(d, "temperature", 5)).isEmpty());
        verify(alerts, never()).save(any());
    }

    @Test
    void noAlert_whenRuleIsStillInCooldown() {
        Device d = device();
        when(rules.findByDeviceId(1L))
                .thenReturn(List.of(rule(d, "temperature", Operator.GREATER_THAN, 40)));
        when(alerts.existsByRuleIdAndTriggeredAtAfter(eq(10L), any(Instant.class))).thenReturn(true);

        assertTrue(engine.evaluate(reading(d, "temperature", 45)).isEmpty());
        verify(alerts, never()).save(any());
    }
}
```

**`DeviceServiceTest.java`**: `DeviceService` now needs four repositories, so the test needs four mocks, and the two delete tests change. The other six tests stay exactly as in step 3. Replace only these parts:

```java
// [NEW – STEP 5] extra imports
import com.gloriane.boatiotbackend.repository.AlertRepository;
import com.gloriane.boatiotbackend.repository.AlertRuleRepository;
import com.gloriane.boatiotbackend.repository.ReadingRepository;
import org.mockito.InOrder;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;

// ... inside the class:

    // [OLD – STEP 3] one fake was enough
    // @Mock DeviceRepository devices;
    // @InjectMocks DeviceService service;

    // [NEW – STEP 5] DeviceService now uses four repositories
    @Mock DeviceRepository devices;
    @Mock ReadingRepository readings;
    @Mock AlertRuleRepository rules;
    @Mock AlertRepository alerts;
    @InjectMocks DeviceService service;

    // [OLD – STEP 3]
    // @Test
    // void delete_whenExists_deletesTheDevice() {
    //     Device d = device(1L, "Sensor A", "temperature");
    //     when(devices.findById(1L)).thenReturn(Optional.of(d));
    //     service.delete(1L);
    //     verify(devices).delete(d);
    // }
    //
    // @Test
    // void delete_whenMissing_throwsNotFound_andDeletesNothing() {
    //     when(devices.findById(99L)).thenReturn(Optional.empty());
    //     assertThrows(ResourceNotFoundException.class, () -> service.delete(99L));
    //     verify(devices, never()).delete(any());
    // }

    // [NEW – STEP 5] checks the ORDER: children first, then the device
    @Test
    void delete_removesChildrenBeforeTheDevice() {
        Device d = device(1L, "Sensor A", "temperature");
        when(devices.findById(1L)).thenReturn(Optional.of(d));

        service.delete(1L);

        InOrder order = inOrder(alerts, rules, readings, devices);
        order.verify(alerts).deleteAllForDevice(1L);
        order.verify(rules).deleteAllForDevice(1L);
        order.verify(readings).deleteAllForDevice(1L);
        order.verify(devices).delete(d);
    }

    // [NEW – STEP 5]
    @Test
    void delete_whenMissing_throwsNotFound_andDeletesNothing() {
        when(devices.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.delete(99L));

        verifyNoInteractions(alerts, rules, readings);     // nothing at all was touched
        verify(devices, never()).delete(any());
    }
```

Run `./mvnw test`. If a test fails with `NullPointerException` on `DeviceService`, you forgot one of the four `@Mock` lines.

## 5.11 Try it in Postman

Log in as admin first. The simulated temperature starts between 20 and 30 and drifts slowly, so pick thresholds it will really cross.

| # | Request | Expected |
| --- | --- | --- |
| 1 | `POST /api/devices` `{"name":"Engine sensor","type":"temperature"}` | **201**, note the `id` |
| 2 | wait 10 seconds, then `GET /api/devices/{{deviceId}}/readings` | **200** with `temperature` and `battery` readings |
| 3 | `POST /api/devices/{{deviceId}}/rules` `{"metric":"temperature","operator":"GREATER_THAN","threshold":25}` | **201** |
| 4 | wait up to a minute, then `GET /api/alerts` | **200** with at least one alert |
| 5 | `POST /api/devices/{{deviceId}}/readings` `{"metric":"temperature","value":99}` | **201**, and an alert appears if the cooldown has passed |
| 6 | `DELETE /api/devices/{{deviceId}}` | **204** |

The console should print an `insert` statement every 5 seconds: that is the simulator working. A rule's alerts are limited to one per minute by the cooldown, so do not expect an alert on every reading.

| Error | Cause | Fix |
| --- | --- | --- |
| no readings appear | no devices exist, or `SchedulingConfig` is missing | create a device; check `@EnableScheduling` |
| `LazyInitializationException` | lazy data read outside a transaction | keep `@Transactional` on `AlertEngine.evaluate` and `AlertService.latest` |
| `Could not resolve placeholder` | wrong YAML indentation | `simulator:` and `alerts:` sit under `app:` at the same level as `jwt:` |
| alerts never trigger | metric name or threshold unreachable | metric must be `temperature` or `battery` |
| delete returns 500 | old delete logic | re-check section 5.9 |
| red method in `ReadingService` | repository still has the old method name | replace `ReadingRepository` as in section 5.3 |

**Commit** in small pieces: `chore: add simulator settings and enable scheduling`, `feat: add alert engine with cooldown and repository queries`, `feat: evaluate alert rules for every new reading`, `feat: add sensor simulator`, `feat: add alerts endpoint`, `fix: delete readings, rules and alerts before deleting a device`, `test: cover DeviceService update and delete with child cleanup`.

---

# Step 6: Live updates with WebSocket

**Goal:** the server **pushes** every new reading and alert to connected clients instantly, so a dashboard never has to keep asking "is there anything new?".

**Concepts**

- **WebSocket** is a connection that stays open, so the server can send data whenever it wants. Normal HTTP only answers when asked.
- **STOMP** is a simple messaging protocol that runs on top of WebSocket. It adds **topics**: clients **subscribe** to a topic, and the server **publishes** to it.
- A **broker** delivers published messages to every subscriber. We use Spring's small built-in in-memory broker, which is plenty for this project.
- **The authentication problem:** a browser cannot add an `Authorization` header to a WebSocket handshake. So the handshake is left open, and the **token is checked in the STOMP `CONNECT` message** instead. Nobody receives anything until `CONNECT` passes the check.
- **CORS** is the browser rule that decides which websites may call your API. The future React app runs on `http://localhost:5173`, so we allow that origin.

```
simulator / API ─▶ ReadingService ─▶ saves the reading
                        │
                        ├─▶ LiveUpdatePublisher ─▶ /topic/readings ─▶ every subscriber
                        └─▶ AlertEngine ─▶ new alerts ─▶ LiveUpdatePublisher ─▶ /topic/alerts ─▶ every subscriber
```

## 6.1 Setting in `application.yml`

Add this under `app:` (same indentation as `jwt:`, `simulator:` and `alerts:`):

```yaml
  # [NEW – STEP 6]
  cors:
    allowed-origins: http://localhost:5173      # the address of the React dev server (Vite)
```

## 6.2 `ReadingEvent` (package `dto`, the same package as your other DTOs)

The existing `ReadingResponse` has no device id, and a dashboard must know which device a live reading belongs to.

```java
package com.gloriane.boatiotbackend.dto;

import com.gloriane.boatiotbackend.entity.Reading;

import java.time.Instant;

public record ReadingEvent(
        Long deviceId,
        String deviceName,
        String metric,
        double value,
        Instant recordedAt) {

    public static ReadingEvent from(Reading r) {
        return new ReadingEvent(r.getDevice().getId(), r.getDevice().getName(),
                r.getMetric(), r.getValue(), r.getRecordedAt());
    }
}
```

## 6.3 `LiveUpdatePublisher` (package `service`)

```java
package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.AlertResponse;
import com.gloriane.boatiotbackend.dto.ReadingEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LiveUpdatePublisher {

    private final SimpMessagingTemplate messaging;          // Spring's tool for sending a message to a topic

    public void publishReading(ReadingEvent event) {
        messaging.convertAndSend("/topic/readings", event);   // object → JSON → every subscriber of /topic/readings
    }

    public void publishAlert(AlertResponse alert) {
        messaging.convertAndSend("/topic/alerts", alert);
    }
}
```

## 6.4 `StompAuthInterceptor`: checks the token on connect (package `config`)

```java
package com.gloriane.boatiotbackend.config;

import com.gloriane.boatiotbackend.service.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class StompAuthInterceptor implements ChannelInterceptor {    // an interceptor = a checkpoint for messages

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {     // runs for EVERY incoming STOMP message
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {   // we only care about CONNECT
            String header = accessor.getFirstNativeHeader("Authorization");
            if (header == null || !header.startsWith("Bearer ")) {
                throw new MessagingException("Missing token");                  // throwing rejects the connection
            }
            String token = header.substring(7);
            if (!jwtService.isValid(token)) {
                throw new MessagingException("Invalid or expired token");
            }
            try {
                UserDetails user = userDetailsService
                        .loadUserByUsername(jwtService.extractUsername(token));
                accessor.setUser(new UsernamePasswordAuthenticationToken(
                        user, null, user.getAuthorities()));                    // remember who is connected
            } catch (UsernameNotFoundException e) {
                throw new MessagingException("Unknown user");
            }
        }
        return message;                                                         // everything else passes through
    }
}
```

## 6.5 `WebSocketConfig` (package `config`)

```java
package com.gloriane.boatiotbackend.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker            // switches on STOMP messaging
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final StompAuthInterceptor authInterceptor;

    @Value("${app.cors.allowed-origins:http://localhost:5173}")
    private String[] allowedOrigins;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns(allowedOrigins);   // clients connect to ws://localhost:8081/ws
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");               // anything sent to /topic/... reaches all subscribers
        registry.setApplicationDestinationPrefixes("/app");  // reserved for client-to-server messages (unused for now)
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authInterceptor);          // run our token check on CONNECT
    }
}
```

## 6.6 `SecurityConfig`: open the handshake and allow the browser app (replace the whole file)

```java
package com.gloriane.boatiotbackend.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;                              // [NEW – STEP 6]
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;                                  // [NEW – STEP 6]
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;                                  // [NEW – STEP 6]
import org.springframework.web.cors.CorsConfigurationSource;                            // [NEW – STEP 6]
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;                    // [NEW – STEP 6]

import java.util.List;                                                                  // [NEW – STEP 6]

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(Customizer.withDefaults())                                  // [NEW – STEP 6] use the CORS settings defined below
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e.authenticationEntryPoint(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/ws/**").permitAll()                        // [NEW – STEP 6] handshake only; the token is checked on STOMP CONNECT
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/**").hasAnyRole("ADMIN", "VIEWER")
                .requestMatchers("/api/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    // [NEW – STEP 6] which websites (origins) may call the REST API from a browser
    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins:http://localhost:5173}") List<String> origins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
```

> **Is an open `/ws` safe?** Yes. Opening the connection gives away no data, and nobody receives anything until `CONNECT` passes the token check.

## 6.7 `ReadingService`: publish after saving (replace the file)

```java
package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.ReadingEvent;                    // [NEW – STEP 6]
import com.gloriane.boatiotbackend.dto.ReadingRequest;
import com.gloriane.boatiotbackend.dto.ReadingResponse;
import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.entity.Reading;
import com.gloriane.boatiotbackend.exception.ResourceNotFoundException;
import com.gloriane.boatiotbackend.repository.DeviceRepository;
import com.gloriane.boatiotbackend.repository.ReadingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ReadingService {

    private final ReadingRepository readings;
    private final DeviceRepository devices;
    private final AlertEngine alertEngine;
    private final LiveUpdatePublisher publisher;                        // [NEW – STEP 6]

    public List<ReadingResponse> history(Long deviceId) {
        if (!devices.existsById(deviceId)) {
            throw new ResourceNotFoundException("Device " + deviceId + " not found");
        }
        return readings.findTop100ByDeviceIdOrderByRecordedAtDesc(deviceId)
                .stream().map(ReadingResponse::from).toList();
    }

    public ReadingResponse add(Long deviceId, ReadingRequest req) {
        Device device = devices.findById(deviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Device " + deviceId + " not found"));
        return record(device, req.metric(), req.value());
    }

    public ReadingResponse record(Device device, String metric, double value) {
        Reading r = new Reading();
        r.setDevice(device);
        r.setMetric(metric);
        r.setValue(value);
        Reading saved = readings.save(r);

        // [OLD – STEP 5] the results of the engine were thrown away
        // alertEngine.evaluate(saved);   // step 6 will also publish the results over WebSocket

        // [NEW – STEP 6] publish only AFTER saving, so clients never see data that is not in the database
        publisher.publishReading(ReadingEvent.from(saved));              // every reading goes to /topic/readings
        alertEngine.evaluate(saved).forEach(publisher::publishAlert);    // every NEW alert goes to /topic/alerts

        return ReadingResponse.from(saved);
    }
}
```

## 6.8 Unit test for `ReadingService`

**`ReadingServiceTest.java`**
```java
package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.AlertResponse;
import com.gloriane.boatiotbackend.dto.ReadingEvent;
import com.gloriane.boatiotbackend.dto.ReadingRequest;
import com.gloriane.boatiotbackend.dto.ReadingResponse;
import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.entity.Operator;
import com.gloriane.boatiotbackend.entity.Reading;
import com.gloriane.boatiotbackend.exception.ResourceNotFoundException;
import com.gloriane.boatiotbackend.repository.DeviceRepository;
import com.gloriane.boatiotbackend.repository.ReadingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReadingServiceTest {

    @Mock ReadingRepository readings;
    @Mock DeviceRepository devices;
    @Mock AlertEngine alertEngine;
    @Mock LiveUpdatePublisher publisher;
    @InjectMocks ReadingService service;

    private Device device() {
        Device d = new Device();
        d.setId(1L);
        d.setName("Engine sensor");
        return d;
    }

    @Test
    void record_savesReading_andPublishesReadingAndAlerts() {
        when(readings.save(any(Reading.class))).thenAnswer(inv -> inv.getArgument(0));
        AlertResponse alert = new AlertResponse(5L, 1L, "Engine sensor", "temperature",
                Operator.GREATER_THAN, 40, 45, Instant.now());
        when(alertEngine.evaluate(any(Reading.class))).thenReturn(List.of(alert));

        ReadingResponse result = service.record(device(), "temperature", 45);

        assertEquals(45, result.value());
        verify(publisher).publishReading(any(ReadingEvent.class));     // the reading was published
        verify(publisher).publishAlert(alert);                         // and so was the alert
    }

    @Test
    void record_withoutAlerts_publishesOnlyTheReading() {
        when(readings.save(any(Reading.class))).thenAnswer(inv -> inv.getArgument(0));
        when(alertEngine.evaluate(any(Reading.class))).thenReturn(List.of());

        service.record(device(), "temperature", 20);

        verify(publisher).publishReading(any(ReadingEvent.class));
        verify(publisher, never()).publishAlert(any());
    }

    @Test
    void add_whenDeviceMissing_throwsNotFound_andPublishesNothing() {
        when(devices.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.add(99L, new ReadingRequest("temperature", 20)));

        verifyNoInteractions(publisher);
    }

    @Test
    void history_whenDeviceMissing_throwsNotFound() {
        when(devices.existsById(99L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> service.history(99L));
    }
}
```

## 6.9 Test it with a small client

Postman cannot easily speak STOMP, so use a tiny Node.js script. It lives in a folder **outside your project**, so it never ends up in Git.

**Create the folder and install the libraries (PowerShell):**
```powershell
cd $HOME\Desktop
mkdir ws-test
cd ws-test
npm init -y
npm install @stomp/stompjs ws
```

**Create `test.js`:** run `notepad test.js` in that folder, click **Yes** to create the file, paste the code below and save.
```javascript
const { Client } = require('@stomp/stompjs');
Object.assign(global, { WebSocket: require('ws') });     // Node has no built-in WebSocket for this library

const token = process.argv[2];                            // first argument: the JWT
const port = process.argv[3] || '8081';                   // second argument: the port

const client = new Client({
  brokerURL: `ws://localhost:${port}/ws`,
  connectHeaders: { Authorization: `Bearer ${token}` },   // the token travels in the STOMP CONNECT message
  reconnectDelay: 0,                                       // do not retry automatically
  onConnect: () => {
    console.log('Connected');
    client.subscribe('/topic/readings', m => console.log('READING', m.body));
    client.subscribe('/topic/alerts', m => console.log('ALERT  ', m.body));
  },
  onStompError: f => console.error('STOMP error:', f.headers['message']),
  onWebSocketError: e => console.error('WebSocket error:', e.message),
});

client.activate();
```

**Run it:**

1. Start the database and the app. **Restart the app** after adding the code. It does not reload itself.
2. In Postman, send `Login admin` and copy the fresh `token` (collection **Variables** tab).
3. Make sure a device exists, and ideally a rule such as `temperature GREATER_THAN 15.5`.
4. Run: `node test.js YOUR_TOKEN 8081`

You should see `Connected` and then lines like these every 5 seconds:

```
READING {"deviceId":1,"deviceName":"Engine sensor","metric":"temperature","value":24.3,"recordedAt":"2026-12-16T13:30:27Z"}
READING {"deviceId":1,"deviceName":"Engine sensor","metric":"battery","value":99.8,"recordedAt":"2026-12-16T13:30:27Z"}
ALERT   {"id":3,"deviceId":1,"deviceName":"Engine sensor","metric":"temperature",...}
```

Then check three more things:

- **It is instant:** while the script runs, send `POST /api/devices/1/readings` with `{"metric":"temperature","value":99}`. A `READING` line appears immediately.
- **Bad tokens are rejected:** `node test.js` and `node test.js abc123 8081` print a `STOMP error`, not `Connected`.
- **Alerts arrive live:** an `ALERT` line appears when a reading crosses a rule's limit (at most once per minute per rule).

| Problem | Cause | Fix |
| --- | --- | --- |
| `WebSocket error: Unexpected server response: 401` | the running app does not have the `/ws/**` rule yet | check `SecurityConfig`, then **restart the app** |
| `STOMP error: Missing token` / `Invalid or expired token` | no, wrong or expired token | log in again and use a fresh token (they last one hour) |
| `Connected` but no messages | no devices, simulator off, or wrong topic | create a device; check `SIMULATOR_ENABLED`; topics start with `/topic/` |
| browser: `403 Invalid CORS request` | origin not allowed | `app.cors.allowed-origins` must match the browser address exactly, including the port |
| `Could not resolve placeholder 'app.cors...'` | wrong YAML indentation | `cors:` sits under `app:` at the same level as `jwt:` |
| `No qualifying bean of type SimpMessagingTemplate` | `WebSocketConfig` missing or without its annotation | check the file and `@EnableWebSocketMessageBroker` |
| `Cannot find module '@stomp/stompjs'` | wrong folder | run `node test.js` in the folder where you ran `npm install` |
| `ECONNREFUSED` | app not running or wrong port | start the app; pass the right port as the second argument |

**Commit** in small pieces: `chore: add allowed CORS origins setting`, `feat: add LiveUpdatePublisher and ReadingEvent`, `feat: add WebSocket config with JWT check on connect`, `feat: allow WebSocket handshake and configure CORS`, `feat: publish readings and alerts over WebSocket`, `test: add ReadingService unit tests`.

---

# Final configuration and checklist

## The finished `application.yml`

This is the whole file after all six steps.

```yaml
server:
  port: 8081

spring:
  application:
    name: boat-iot-backend
  datasource:
    url: jdbc:postgresql://localhost:5432/sensorwatch
    username: sensorwatch
    password: sensorwatch
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: true

app:
  jwt:
    secret: ${JWT_SECRET:demo-only-secret-change-me-in-production-0123456789}
    expiration-ms: 3600000
  simulator:
    enabled: ${SIMULATOR_ENABLED:true}
    interval-ms: 5000
  alerts:
    cooldown-seconds: 60
  cors:
    allowed-origins: http://localhost:5173
```

## Keeping the JWT secret out of your code

The line `${JWT_SECRET:demo-...}` means "use the environment variable `JWT_SECRET` if it exists, otherwise the demo value". You only have to create the variable; no code changes.

**1. Generate a strong random secret** (at least 32 characters):
```powershell
# Windows PowerShell
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```
```bash
# macOS / Linux
openssl rand -base64 48
```

**2. Use it:**

| Where | How |
| --- | --- |
| IntelliJ | **Run → Edit Configurations → BoatIotBackendApplication → Modify options → Environment variables**, enter `JWT_SECRET=your-generated-secret` |
| Windows (permanent) | `setx JWT_SECRET "your-generated-secret"`, then open a **new** terminal |
| macOS / Linux (current terminal) | `export JWT_SECRET="your-generated-secret"` |
| Docker Compose (later) | a `.env` file with `JWT_SECRET=...` (add `.env` to `.gitignore`) |
| A hosting service | the service's **Environment variables** page, with a different secret from your local one |

Changing the secret logs everyone out, because old tokens no longer match. Never print the secret in logs or commit it to Git.

## Rebuild checklist

Use this to check that your copy is complete.

**Step 1: setup**
- [ ] Docker container `sensorwatch-db` is running (`docker ps`)
- [ ] the app starts and prints `Started BoatIotBackendApplication`

**Step 2: data model**
- [ ] 3 enums, 5 entities and 5 repositories exist
- [ ] `\dt` in psql lists `alert`, `alert_rule`, `device`, `reading`, `users`

**Step 3: REST API**
- [ ] 6 DTOs, 2 exception classes, 3 services, 3 controllers
- [ ] the Postman table of step 3 passes; `DeviceServiceTest` is green

**Step 4: JWT security**
- [ ] jjwt dependencies and `app.jwt` settings added
- [ ] `JwtService`, `CustomUserDetailsService`, `AuthService`, `AuthController`, `JwtAuthFilter`, `DataSeeder`, new `SecurityConfig`
- [ ] the 8 Postman checks pass (401, 200, 403 as listed)

**Step 5: simulator and alerts**
- [ ] `SchedulingConfig`, `SensorSimulator`, `AlertEngine`, `AlertService`, `AlertController`, `AlertResponse`
- [ ] repositories extended; deletes fixed; `AlertEngineTest` green
- [ ] readings appear by themselves; a rule produces an alert; deleting a device returns 204

**Step 6: WebSocket**
- [ ] `ReadingEvent`, `LiveUpdatePublisher`, `StompAuthInterceptor`, `WebSocketConfig`; `SecurityConfig` and `ReadingService` updated
- [ ] `node test.js <token>` prints `Connected` and live readings; bad tokens are rejected

**Final**
- [ ] `./mvnw test` ends in `BUILD SUCCESS` (Docker and the database must be running, because `BoatIotBackendApplicationTests` starts the whole app)
- [ ] `git status` is clean, and nothing from `.idea/`, `target/` or `.env` is committed

---

# Glossary

| Term | Plain-English meaning |
| --- | --- |
| **Annotation** | a label starting with `@` that tells Spring or Lombok what a class or method is for |
| **Bean** | an object created and managed by Spring (anything marked `@Service`, `@Component`, `@Configuration` or returned from a `@Bean` method) |
| **Dependency injection** | you declare what a class needs, and Spring hands it in. You never write `new` for services |
| **Entity** | a Java class that is a database table |
| **Repository** | an interface that reads and writes an entity's table |
| **DTO** | a class that defines the shape of data entering or leaving the API |
| **Controller** | a class that maps URLs to methods |
| **Service** | a class that holds the logic |
| **Record** | a short, immutable Java class, perfect for DTOs |
| **JPA / Hibernate** | the standard and the library that map Java objects to tables |
| **Derived query** | a repository method whose name *is* the query, like `findTop100ByDeviceIdOrderByRecordedAtDesc` |
| **Lazy loading** | a related object is only fetched when you use it; this needs an open transaction |
| **Transaction** | a group of database actions that all succeed or all fail |
| **Foreign key** | a column that points to a row in another table |
| **JWT** | a signed token that proves who you are without the server keeping a session |
| **BCrypt** | a one-way password scrambler, so passwords are never stored as plain text |
| **Filter** | a guard that inspects every request before it reaches a controller |
| **401 / 403** | not logged in / logged in but not allowed |
| **CORS** | the browser rule that decides which websites may call your API |
| **WebSocket** | a connection that stays open so the server can push data |
| **STOMP** | a messaging protocol on top of WebSocket, with topics and subscriptions |
| **Topic** | a named channel (`/topic/readings`) that subscribers listen to |
| **Scheduled job** | a method that runs again and again on a timer |
| **Cooldown** | a waiting period that stops the same alert from firing repeatedly |
| **Mock** | a fake copy of a class used in a unit test |
| **Unit test** | a test of one class on its own, with fakes for everything else |

---

# Troubleshooting

## Application and database

| Symptom | Cause | Fix |
| --- | --- | --- |
| `Connection to localhost:5432 refused` (also in `BoatIotBackendApplicationTests`) | PostgreSQL is not running | open Docker Desktop, `docker ps -a`, then `docker start sensorwatch-db` |
| `Port 8081 was already in use` | another program uses the port, often an earlier run of this app | stop the old run (red square in IntelliJ), or change `server.port` |
| everything returns 401 | missing, expired or wrongly pasted token | send `Login admin` again; tokens last one hour |
| 403 | the token belongs to a viewer | log in as `admin` |
| 404 | wrong URL, doubled `/api/api`, or a deleted device id | recheck the URL, use the real `id` from `GET /api/devices` |
| 405 | wrong HTTP method (for example `POST /api/alerts`) | `/api/alerts` only accepts GET; create **rules** at `POST /api/devices/{id}/rules` |
| a method is red after pulling code | two files out of sync (for example the repository and the service) | replace both files with the versions in this guide |

## IntelliJ

| Symptom | Fix |
| --- | --- |
| `Cannot compile module '...' configured for JVM target 25: the specified fallback SDK version 17 ...` | a leftover extra module without a JDK: **File → Project Structure → Modules**, remove the stray module (this deletes no files), then reload Maven and rebuild |
| red `@Getter`, `@Setter` | **Settings → Compiler → Annotation Processors → Enable annotation processing**, then **Build → Rebuild Project** |
| red imports everywhere | click **Reload** in the Maven tool window; check the `package` line matches the folder |
| renamed a class and everything is red | rename with `Shift+F6` (Refactor → Rename) so IntelliJ updates every use |

## Git

| Symptom | Fix |
| --- | --- |
| stuck in a screen full of text (`:` at the bottom) | that is Git's pager: press `q`. Disable it with `git config --global core.pager ""` |
| `git switch mastergit pull` fails | two commands ran together: put each command on its own line |
| `Your branch is based on 'origin/...', but the upstream is gone` | the branch was deleted on GitHub after merging: switch to `master`, `git pull`, `git fetch --prune`, and delete the old local branch |
| `cannot delete branch ... used by worktree` | you are on that branch: `git switch master` first |
| `not fully merged` when deleting after a squash merge | check the files are on `master`, then `git branch -D <name>` |
| committed to `master` by mistake (not pushed) | `git switch -c feature/xx` (moves your commit to a branch), then `git switch master` and `git reset --hard origin/master` |
| `<<<<<<<` markers in a file | a merge conflict: edit the file, keep what you want, delete the marker lines, then `git add` and commit. Never commit the markers |
| a pull request stays on "Checking for the ability to merge" | refresh the page, or close and reopen the pull request |
| a file you did not mean to change shows as modified (for example only blank lines) | `git diff -w <file>` to confirm, then `git restore <file>` |

---

# What comes next

The backend is complete. The planned next steps:

1. **React dashboard** (`feature/07-react-dashboard`): a login page that stores the token, a device list from the REST API, live charts fed by the WebSocket topics, and an alert panel. Built with Vite, React and TypeScript in a `frontend` folder.
2. **Docker and CI:** a `Dockerfile` for the backend, a `docker-compose.yml` that starts the database, backend and frontend with one command, and a GitHub Actions workflow that runs the tests on every push. Use the same Java version everywhere (Java 25 here).
3. **Integration tests with Testcontainers**, so tests run against a real PostgreSQL in a throwaway container, which also lets CI run them without a pre-installed database.
4. **Polish:** OpenAPI/Swagger documentation, pagination for readings, refresh tokens, and a scheduled cleanup of old readings.

The simulator adds about 35,000 rows per device per day at the default settings. That is fine for local development. For a deployed demo, raise `app.simulator.interval-ms` to 15000 or 30000.
