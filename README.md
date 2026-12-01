# Motion Studio – First Java CRUD REST

**Student ID:** 79823 (Nazar Koldun)

A Spring Boot CRUD application that exposes its data through a JSON **REST API**.
It started as the Laboratory 1 project and was extended for the *First Java CRUD REST* assignment.

Motion Studio is a playground for text animations. You write a piece of text, choose a font,
a color gradient and an **animation preset** (effect + timing), and watch the text appear on
the stage. Scenes are saved to the gallery and can be played in a fullscreen **Showcase**.

The main entity managed by the REST API is the **Scene** (instead of a customer, which the
assignment allows). A scene has an `id`, a `title` (its name), a `text`, a font, a size, two
gradient colors and a reference to an animation preset.

The web interface (HTML/CSS/JS in `src/main/resources/static`) uses the **same REST API and the
same H2 database**, so anything created through the API is visible in the UI and vice versa.

![Studio](doc/studio.png)

## Tech stack

Java 21, Spring Boot 3.5 (Web, Data JPA, Validation), H2 database,
vanilla HTML/CSS/JS frontend served by Spring Boot, JUnit 5 + MockMvc, Docker.

## Architecture

```
src/main/java/com/nazarkoldun/motionstudio
├── model/        JPA entities (AnimationPreset, Scene) and enums (EffectType, Easing, StudioFont)
├── repository/   Spring Data JPA repositories (SQL is generated from method names / JPQL)
├── service/      Business logic (PresetService, SceneService), NotFoundException, ConflictException
├── api/          REST controllers, DTOs (records) and GlobalExceptionHandler
├── session/      SessionManager (in-memory sessions) + SessionFilter (cookie MS_SID)
├── middleware/   RequestLoggingFilter (request id, timing, access log)
└── config/       DataSeeder (starter presets and scenes)
```

A request goes through:
`RequestLoggingFilter → SessionFilter → Controller → Service → Repository → H2`.

- **Controller** reads the path / query parameters and the JSON body (`@RequestBody` + `@Valid`)
  and converts entities to response DTOs. Spring (Jackson) serializes them to JSON.
- **Service** contains the logic; if an entity is missing it throws `NotFoundException`.
- **GlobalExceptionHandler** (`@RestControllerAdvice`) turns exceptions into HTTP errors:
  `NotFoundException` → 404, validation errors / malformed JSON / wrong id type → 400,
  constraint conflicts → 409.
- **Data** is stored in an H2 file database (`./data/motionstudio`, in Docker the `motion-data` volume).

## Running the application

Only Docker is required (the image builds the project with Maven and runs all tests):

```bash
docker compose up -d --build     # build and start
docker compose logs -f           # follow logs
docker compose down              # stop (add -v to also delete the database volume)
```

The application is available at <http://localhost:8080>, the API at <http://localhost:8080/api>.

If port 8080 is already used, choose another one:

```bash
APP_PORT=8081 docker compose up -d --build          # bash
$env:APP_PORT=8081; docker compose up -d --build    # PowerShell
```

Alternatively, with JDK 21 and Maven installed: `mvn spring-boot:run` (tests: `mvn test`).

## REST API

Base URL: `http://localhost:8080/api`. All requests and responses use JSON.

### Scenes (main CRUD resource)

| Method | Endpoint                    | Description                         | Success | Errors   |
|--------|-----------------------------|-------------------------------------|---------|----------|
| GET    | `/api/scenes`               | Return all scenes                   | 200     |          |
| GET    | `/api/scenes/{id}`          | Return a scene by ID                | 200     | 404, 400 |
| POST   | `/api/scenes`               | Create a scene                      | 201     | 400, 404 |
| PUT    | `/api/scenes/{id}`          | Update a scene                      | 200     | 400, 404 |
| DELETE | `/api/scenes/{id}`          | Delete a scene                      | 204     | 404      |
| GET    | `/api/scenes?name=hello`    | Filter scenes by name (title, case-insensitive, partial match) | 200 | |
| GET    | `/api/scenes?q=hello`       | Search in title **and** text        | 200     |          |
| GET    | `/api/scenes/statistics`    | Total number of scenes + contributor ID (added by partner via PR) | 200 | |
| POST   | `/api/scenes/{id}/play`     | Count a play                        | 200     | 404      |
| POST   | `/api/scenes/{id}/like`     | Like / un-like (once per session)   | 200     | 404      |

### Other endpoints

| Method | Endpoint             | Description                                           |
|--------|----------------------|-------------------------------------------------------|
| GET    | `/api/info`          | Student ID, application name and version (no authentication) |
| GET    | `/api/presets`       | List animation presets (full CRUD as for scenes, `DELETE` returns 409 if a preset is used) |
| GET    | `/api/meta`          | Effects, easings and fonts for the forms              |
| GET    | `/api/session`       | Current session info                                  |

### Status codes

| Code | When |
|------|------|
| 200 OK          | Successful GET / PUT |
| 201 Created     | Successful POST |
| 204 No Content  | Successful DELETE |
| 400 Bad Request | Validation failed (`fieldErrors` lists wrong fields), malformed JSON, non-numeric id |
| 404 Not Found   | Scene / preset with the given id does not exist, unknown URL |
| 409 Conflict    | Duplicate preset name, deleting a preset that is used by a scene |

Error body example:

```json
{
  "timestamp": "2026-12-01T15:52:04.314Z",
  "status": 404,
  "error": "Not Found",
  "message": "Scene with id 999 not found",
  "path": "/api/scenes/999",
  "fieldErrors": null
}
```

## Example requests

Ready-to-run requests are in [`api-requests.http`](api-requests.http)
(IntelliJ IDEA HTTP Client / VS Code REST Client). The same with curl:

```bash
# application info
curl http://localhost:8080/api/info
# {"studentId":"79823","applicationName":"Motion Studio","version":"1.0.0"}

# all scenes / one scene
curl http://localhost:8080/api/scenes
curl http://localhost:8080/api/scenes/1

# filter by name
curl "http://localhost:8080/api/scenes?name=hello"

# create (201 Created)
curl -i -X POST http://localhost:8080/api/scenes \
  -H "Content-Type: application/json" \
  -d '{"title":"REST demo","text":"Hello REST API","font":"MONO","fontSizePx":48,"colorFrom":"#ff0000","colorTo":"#00ff00","presetId":1}'

# update (200 OK)
curl -i -X PUT http://localhost:8080/api/scenes/1 \
  -H "Content-Type: application/json" \
  -d '{"title":"Welcome (edited)","text":"Updated through REST","font":"PLAYFAIR","fontSizePx":72,"colorFrom":"#f9a8d4","colorTo":"#a78bfa","presetId":1}'

# delete (204 No Content)
curl -i -X DELETE http://localhost:8080/api/scenes/2

# errors
curl -i http://localhost:8080/api/scenes/999                     # 404 Not Found
curl -i -X POST http://localhost:8080/api/scenes \
  -H "Content-Type: application/json" -d '{}'                    # 400 Bad Request

# statistics (partner's endpoint)
curl http://localhost:8080/api/scenes/statistics
```

Allowed `font` values: `PLAYFAIR`, `SPACE_GROTESK`, `BEBAS`, `PACIFICO`, `MONO`, `SYSTEM` (see `GET /api/meta`).

## Tests

`MotionStudioApiTest` (Spring Boot + MockMvc, in-memory H2) covers the full CRUD flow,
filtering by name, `/api/info`, 400 / 404 / 409 errors and session likes.
Tests run automatically during `docker compose up --build`.

## Team collaboration (Pull Requests)

| Pull Request | Description |
|--------------|-------------|
| TODO: link to the merged PR in this repository | Partner added `GET /api/scenes/statistics` |
| TODO: link to the merged PR in the partner's repository | I added the equivalent statistics endpoint (`contributorStudentId: 79823`) |

## Screenshots

All screenshots are stored in the [`doc`](doc) directory.

| What | Screenshot |
|------|------------|
| Application running locally | ![running](doc/rest-01-running.png) |
| GET all scenes | ![get all](doc/rest-02-get-all.png) |
| GET scene by id | ![get by id](doc/rest-03-get-by-id.png) |
| POST – create (201) | ![post](doc/rest-04-post.png) |
| PUT – update (200) | ![put](doc/rest-05-put.png) |
| DELETE (204) | ![delete](doc/rest-06-delete.png) |
| Filtering `?name=` | ![filter](doc/rest-07-filter.png) |
| Error 404 Not Found | ![404](doc/rest-08-error-404.png) |
| Error 400 Bad Request | ![400](doc/rest-09-error-400.png) |
| `GET /api/info` | ![info](doc/rest-10-info.png) |
| `GET /api/scenes/statistics` | ![statistics](doc/rest-11-statistics.png) |

Screenshots from Laboratory 1:

| Presets | Gallery |
|---------|---------|
| ![Presets](doc/presets.png) | ![Gallery](doc/gallery.png) |

## Requirements analysis (from Laboratory 1)

### User stories

**1. Create an animation preset**

As a creator, I want to build my own animation preset from an effect, easing and timing, so that I can reuse the same animation style in many scenes.

- [ ] The user can choose an effect, easing, duration, delay, stagger and repeat count in one form.
- [ ] A live preview shows the animation while the form is being edited.
- [ ] The preset is saved only when the name and all values are valid; otherwise an error is shown next to the wrong field.

**2. Create a scene**

As a creator, I want to write a text and pick a font, gradient and preset for it, so that I can quickly get a finished animated title.

- [ ] The new scene appears in the gallery right after saving.
- [ ] The scene can be opened and played on the stage with the chosen preset.
- [ ] The user can edit or delete the scene later.

**3. Like a scene**

As a visitor, I want to like the scenes I enjoy, so that the best animations are easy to notice.

- [ ] One click on the heart adds a like, a second click removes it.
- [ ] One session can like a scene only once.
- [ ] The like counter in the gallery updates immediately.

**4. Present scenes in the Showcase**

As a presenter, I want to play all scenes one after another in fullscreen, so that I can show my work to an audience without extra tools.

- [ ] The Showcase opens in fullscreen with one click.
- [ ] `←` / `→` switch scenes and `Esc` closes the Showcase.
- [ ] Every scene shown in the Showcase increases its play counter.

### Actors

- **Creator** — a person who creates, edits and deletes animation presets and scenes.
- **Visitor** — a person who browses the gallery, searches, plays and likes scenes, and watches the Showcase.
- **Database (H2)** — an external system that stores presets and scenes so they are kept between restarts.

### Use cases

| # | Use case              | Actor(s)                     |
|---|-----------------------|------------------------------|
| 1 | Create preset         | Creator, Database            |
| 2 | Edit / delete preset  | Creator, Database            |
| 3 | Create scene          | Creator, Database            |
| 4 | Edit / delete scene   | Creator, Database            |
| 5 | Search scenes         | Visitor, Creator, Database   |
| 6 | Play scene            | Visitor, Creator             |
| 7 | Like scene            | Visitor, Database            |
| 8 | Watch Showcase        | Visitor, Creator             |

### Use case diagram

Simplified use case diagram — actor nodes = stick persons, oval nodes = use cases.

```mermaid
flowchart LR
    Creator["🧍 Creator"]
    Visitor["🧍 Visitor"]
    DB["🗄️ Database (H2)"]

    subgraph System["Motion Studio (system boundary)"]
        UC1(["Create preset"])
        UC2(["Edit / delete preset"])
        UC3(["Create scene"])
        UC4(["Edit / delete scene"])
        UC5(["Search scenes"])
        UC6(["Play scene"])
        UC7(["Like scene"])
        UC8(["Watch Showcase"])
    end

    Creator --- UC1
    Creator --- UC2
    Creator --- UC3
    Creator --- UC4
    Creator --- UC5
    Creator --- UC6
    Creator --- UC8

    Visitor --- UC5
    Visitor --- UC6
    Visitor --- UC7
    Visitor --- UC8

    UC1 --- DB
    UC2 --- DB
    UC3 --- DB
    UC4 --- DB
    UC5 --- DB
    UC7 --- DB
```

### Planned features (Product Backlog)

1. Create, edit and delete animation presets with live preview.
2. Create, edit and delete scenes (text, font, gradient, preset).
3. Gallery with search by scene text.
4. Fullscreen Showcase with keyboard navigation.
5. Likes and play counter for scenes (one like per session).
6. Export a scene as a GIF / MP4 video.
7. User accounts, so creators own their scenes and presets.
8. Share a scene by a public link.
9. Custom fonts uploaded by the user.
10. Background music for the Showcase.
