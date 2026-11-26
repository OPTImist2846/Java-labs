# FPV Fleet

Back-end розробка на Java. Система обліку FPV-пілотів, їхніх дронів,
обладнання та журналів польотів.

## Запуск

Потрібні MySQL на `localhost:3306` (`root` / `root`) і Docker.

```
docker compose up -d
./mvnw install -DskipTests
./mvnw -pl fleet-service spring-boot:run
./mvnw -pl maintenance-service spring-boot:run
```

Сервіси: fleet-service http://localhost:8080, maintenance-service http://localhost:8082,
Keycloak: http://localhost:8081. Починаючи з лабораторної №7 проєкт складається з модулів
`common`, `fleet-service` і `maintenance-service`, код лабораторних 1–6 знаходиться в `fleet-service`.
Користувачі Keycloak: `admin/admin` (ADMIN, PILOT), `pilot/pilot` (PILOT), `viewer/viewer` (без ролей).

## Лабораторна робота №1. Spring Security

**Завдання:** закласти фундамент системи: предметна область, базовий CRUD, база даних під контролем
міграцій, простий UI та подвійна автентифікація (OIDC для UI і JWT для API).

**Предметна область.** Облік FPV-пілотів (`Pilot`), їхніх дронів (`Drone`), обладнання (`Equipment`)
і журналів польотів (`FlightLog`). Область легко розширюється надалі: обслуговування дронів,
статистика польотів, навчання пілотів.

### Виконання критеріїв

**AC1. CRUD.** Для всіх сутностей зроблено Controller, Service, Repository, Entity і DTO, мапінг
через MapStruct. REST API: `/api/v1/pilots`, `/api/v1/drones`, `/api/v1/equipment`,
`/api/v1/flight-logs` з операціями GET, POST, PUT, DELETE.

**AC2. Міграції.** Схему створює Liquibase (`src/main/resources/db/changelog`), Hibernate працює
в режимі `validate`.

**AC3. UI.** Сторінки на Thymeleaf за адресою `/ui` дозволяють переглядати, створювати,
редагувати й видаляти записи.

**AC4. OIDC.** При відкритті `/ui` користувача перенаправляє на логін Keycloak, після входу він
повертається в застосунок із сесією. Realm імпортується автоматично з `keycloak/fpv-fleet-realm.json`.

**AC5. JWT.** Запити до `/api/**` обробляє окремий `SecurityFilterChain` без сесії, автентифікація
через заголовок `Authorization: Bearer <token>`.

**AC6. SecurityFilterChain.** DELETE-запити до API і зміна пілотів дозволені лише ролі `ADMIN`,
інакше 403.

**AC7. @PreAuthorize.** Методи сервісів перевіряють ролі незалежно від фільтрів. Наприклад,
`viewer` проходить фільтр як автентифікований, але при читанні дронів отримує 403.

**AC8. Колекція запитів.** Файл `http/fpv-fleet.http` для IntelliJ HTTP Client отримує токени,
проходить повний CRUD і перевіряє відповіді 401, 403 та 404.

### Висновок

Створено основу проєкту на Spring Boot з CRUD, міграціями Liquibase та простим UI. Налаштовано
автентифікацію через Keycloak двома способами (OIDC і JWT) та обмеження доступу на рівні
`SecurityFilterChain` і `@PreAuthorize`.

## Лабораторна робота №2. Unit-тестування

**Завдання:** покрити існуючий код unit-тестами щонайменше на 60%, щоб переконатися, що бізнес-логіка
поводиться так, як задумано, і виявити проблеми в коді.

**Запуск тестів:** `./mvnw verify`. Звіт покриття JaCoCo з'являється в `fleet-service/target/site/jacoco/index.html`,
збірка падає, якщо покриття рядків нижче 60%.

**Результат:** 129 тестів, усі проходять. Покриття рядків 87.8%, інструкцій 89%.

### Виконання критеріїв

**AC1. Звичайні сценарії.** Кожен тест перевіряє реальний результат: поля повернутого DTO, стан
зміненої сутності, HTTP-статус і тіло відповіді, а не лише відсутність винятку.

**AC2. Невалідні дані та граничні значення.** Окремі тести перевіряють неіснуючі ID, відсутній `pilotId`,
дублікати username та email, тривалість польоту `null`, 0 і від'ємну (а 1 хвилина приймається),
порожнє середовище та відсутню дату польоту.

**AC3. Моки.** Залежності замінено через `@Mock` / `@InjectMocks` з `MockitoExtension`. Мапери
підключені як `@Spy` справжньої реалізації MapStruct. Spring-контекст не запускається.

**AC4. Перевірка, що тести ловлять помилки.** Логіку двічі навмисно зламано (див. `docs/lab2`):
у `FlightLogService` умову `<= 0` замінено на `< 0`, а в `PilotService.updatePilot` прибрано `!`
у перевірці унікальності username. В обох випадках відповідні тести впали, після повернення коду
знову пройшли.

**AC5. Ізоляція.** Тести не звертаються до БД, мережі чи файлів, не залежать від порядку і не
використовують `Thread.sleep`. Час у UI-контролері береться з `Clock`, у тестах він фіксований.
Тест `contextLoads`, який потребував MySQL і Keycloak, видалено.

**AC6. Іменування та структура.** Імена мають вигляд `метод_сценарій_очікуванийРезультат`,
наприклад `createLog_nonPositiveDuration_throwsAndDoesNotSave`. Тіло поділено на блоки
Arrange, Act, Assert, для моків використано BDD-стиль `given(...)` / `then(...).should()`.

**AC7. Побічні ефекти.** Виклики `save` і `delete` перевіряються через `then(...).should()` та
`ArgumentCaptor` з перевіркою переданих значень, а в сценаріях помилок перевіряється, що
`save` чи `delete` не викликались.

**AC8. Усі публічні методи.** Для кожного публічного методу `PilotService`, `DroneService`,
`EquipmentService` і `FlightLogService` є і звичайний тест, і тест на помилку або граничне значення.

### Знайдені проблеми

Під час написання тестів у коді виявлено й виправлено чотири проблеми:

1. Сутності з `@Data` і двосторонніми зв'язками мали рекурсивні `equals` / `hashCode`, що призводило
   до `StackOverflowError`. Замінено на `@Getter` / `@Setter`.
2. `PilotService` не перевіряв унікальність email, дублікат падав у базі з помилкою 409.
3. `FlightLogService` приймав нульову чи від'ємну тривалість, порожнє середовище та відсутню дату.
4. `FlightLogUiController` брав поточний час напряму, що робило його нетестованим. Додано `Clock`.

### Висновок

Існуючий код покрито unit-тестами на JUnit 5, Mockito та AssertJ з покриттям 87.8%. Тести
перевіряють як звичайні сценарії, так і обробку помилок, працюють без Spring-контексту і реально
ловлять зламану логіку. Під час тестування знайдено та виправлено чотири дефекти.

## Лабораторна робота №3. Map, Set, Generics, Wildcards

**Завдання:** вісім вправ на колекції `Map` і `Set`, generic-класи та методи, а також upper- і
lower-bounded wildcards.

Код знаходиться в пакеті `com.example.fpvfleet.lab3`, по одному підпакету на тему. Усі завдання
демонструє клас `Lab3Demo`: його можна запустити в IntelliJ або командою

```
./mvnw -pl fleet-service -am compile
java -cp fleet-service/target/classes com.example.fpvfleet.lab3.Lab3Demo
```

### Виконання завдань

**1. Реєстр студентів.** `Student` є record з номером залікової книжки, ім'ям, прізвищем, групою та
середнім балом. `StudentRegistry` зберігає студентів у `LinkedHashMap` за номером залікової, тому
пошук за ID працює швидко, а список виводиться в порядку додавання. Є методи додавання (дублікат
номера не перезаписує існуючого студента), видалення, пошуку за ID, прізвищем і групою та виведення
всіх студентів.

**2. Унікальні елементи.** `UniqueElements.unique` повертає `LinkedHashSet`, тобто прибирає дублікати
і зберігає порядок першої появи. `countOccurrences` повертає `Map` з кількістю входжень кожного
елемента.

**3. Box&lt;T&gt;.** Ящик з необов'язковою місткістю: `put` кладе предмет, `take` дістає перший
покладений і повертає `Optional`. Перевірено з `String`, `Integer`, `Student` та `List<Double>`.

**4. findMax.** Сигнатура `<T extends Comparable<? super T>> T findMax(T[] array)`. Перевірено з
`Integer`, `Double`, `Character`, `String`, а також з `LocalDate`, який реалізує `Comparable` через
батьківський інтерфейс. Порожній масив або `null` в елементах дають `IllegalArgumentException`.

**5. Pair&lt;F, S&gt;.** Пара двох значень будь-яких типів, наприклад `Pair<Integer, String>` і
`Pair<String, List<Integer>>`. Метод `isSameAs` порівнює дві пари за вмістом, а `compare` впорядковує
пари, якщо обидва компоненти порівнювані.

**6. Upper-bounded wildcard.** Абстрактний `Shape` з `getArea()`, підкласи `Circle` і `Rectangle`.
`ShapeCalculator.calculateTotalArea(List<? extends Shape>)` приймає `List<Shape>`, `List<Circle>`
і `List<Rectangle>`.

**7. Lower-bounded wildcard.** `IntegerLists.addToList(List<? super Integer>)` додає числа від 1 до 10
і працює з `List<Integer>`, `List<Number>` та `List<Object>`.

**8. Притулок для тварин.** Ієрархія `Animal`, `Dog`, `Cat` і `Labrador extends Dog`. `AnimalShelter`
тримає окремі списки собак та інших тварин. `addAnimals(List<? super Dog>, Collection<? extends Dog>)`
поєднує обидва види wildcard, тому до списку собак можна додати й `Labrador`. `printAnimalSounds`
проходить по `List<? extends Animal>` і виводить звук кожної тварини.

### Тестування

Кожне завдання покрито unit-тестами за правилами лабораторної №2, разом 85 тестів для lab3.
Тести перевіряють і звичайні сценарії, і помилкові дані. Покриття коду lab3 становить 99%,
загальне покриття проєкту 92%.

### Висновок

На практичних прикладах реалізовано роботу з `Map` і `Set`, generic-класи та методи з обмеженнями
типів, а також показано різницю між `? extends` (читання з колекції підтипів) і `? super`
(запис у колекцію супертипів).

## Лабораторна робота №4. AOP

**Завдання:** винести наскрізну функціональність у три пари «власна анотація + аспект», застосувати
їх у робочому коді та навмисно продемонструвати проблему самовиклику (self-invocation).

Код знаходиться в пакеті `com.example.fpvfleet.aop`. Усі три анотації мають `@Retention(RUNTIME)` і
`@Target(METHOD)`, а pointcut кожного аспекту знаходить їх через `@annotation(...)`.

### Анотації та аспекти

**@Audited, журнал аудиту.** Advice `@AfterReturning` і `@AfterThrowing`. Після кожного створення,
зміни чи видалення пілотів, дронів, обладнання та журналів польотів у нову таблицю `audit_log`
(changeset v3) записується, хто, що і з яким записом зробив і чи вдалося це. Аспект має порядок 50,
тобто стоїть зовні `@PreAuthorize` (порядок 200), тому в журнал потрапляють і заборонені спроби.
Переглянути журнал може лише ADMIN через `GET /api/v1/audit?limit=50`.

**@RateLimited, обмеження частоти.** Advice `@Around`. Для кожного користувача рахує виклики в
ковзному вікні. Якщо ліміт вичерпано, `proceed()` не викликається, а клієнт отримує 429 із заголовком
`Retry-After`. Застосовано до `FlightLogService.createLog`: не більше 5 журналів польотів за хвилину.

**@MaskPersonalData, маскування персональних даних.** Advice `@Around` змінює значення, що
повертається: якщо користувач не ADMIN, email пілотів замінюється на `a***@fpv.local`. Застосовано до
`PilotService.getAllPilots` і `getPilotById`, тому маскування працює і в API, і в UI.

### Проблема самовиклику

`FlightLogService.createLogs` (ендпоінт `POST /api/v1/flight-logs/batch`) створює журнали в циклі
через `this.createLog(...)`. Виклик іде напряму в об'єкт, минаючи проксі, тому `@RateLimited` і
`@Audited` на `createLog` не спрацьовують, і жодного повідомлення про це немає:

| Спосіб виклику | Ліміт | Аудит |
|---|---|---|
| `POST /api/v1/flight-logs` (через проксі) | шостий запит за хвилину отримує 429 | кожен запис потрапляє в журнал |
| `POST /api/v1/flight-logs/batch` (`this.createLog`) | не діє, пакет проходить навіть після вичерпаного ліміту | нічого не записується |

Це залишено навмисно як демонстрацію. Виправити можна, винісши пакетний імпорт в окремий бін або
викликаючи `createLog` через проксі.

### Тестування

Кожен advice перевірено unit-тестами без Spring-контексту: `ProceedingJoinPoint` і `JoinPoint`
замінено моками. `RateLimitAspectTest` перевіряє, що понад ліміт `proceed()` не викликається, а після
закінчення вікна виклики знову дозволені. `MaskPersonalDataAspectTest` перевіряє, що адмін отримує
оригінал, а решта отримує замасковану копію. `AuditAspectTest` перевіряє записи для успіху й відмови.

`SelfInvocationTest` збирає такий самий проксі, як Spring, через `AspectJProxyFactory` і показує
обидва шляхи виклику: зовнішній `createLog` обмежується й аудитується, а `createLogs` мовчки обходить
обидва аспекти.

Тести допомогли знайти реальну проблему: з порядком `HIGHEST_PRECEDENCE` аспект аудиту запускався
раніше за службовий `ExposeInvocationInterceptor` і падав на кожному виклику. Порядок змінено на 50.

Усього в проєкті 264 тести, покриття рядків 93%. У колекції `http/fpv-fleet.http` додано розділи 11–14
для демонстрації кожного аспекту і самовиклику. Розділ 13 вичерпує хвилинний ліміт, тому перед
повторним запуском колекції потрібно зачекати хвилину.

### Висновок

Аудит, обмеження частоти і маскування персональних даних винесено з бізнес-логіки в аспекти й
підключено декларативно анотаціями. На практиці показано, що Spring AOP працює через проксі, тому
виклик анотованого методу всередині того самого класу обходить аспекти.

## Лабораторна робота №6. Quartz Scheduler

**Завдання:** перевести регулярні задачі на Quartz із розкладом у базі даних, щоб перезапуск чи
розгортання нової версії не скасовували й не дублювали їх.

Код знаходиться в пакеті `com.example.fpvfleet.scheduling`.

### Рутинні задачі

**Очищення журналу аудиту (`AuditCleanupJob`).** Журнал з лабораторної №4 росте з кожною дією, тому
старі записи видаляються пачками. Параметри в `JobDataMap`: `retentionDays` (90) і `batchSize` (500).
Завдання має два cron-тригери: `audit-cleanup-nightly` щоночі о 03:00 використовує значення за
замовчуванням, а `audit-cleanup-monthly-deep` першого числа кожного місяця перевизначає
`retentionDays` на 30 для глибокого очищення.

**Статистика польотів (`FlightStatsJob`).** Раз на годину перераховує кількість польотів і хвилин кожного
пілота за останні `periodDays` (30) днів у таблицю `pilot_flight_stats`. Результат доступний через
`GET /api/v1/stats/pilots`.

### Виконання критеріїв

**Схема та JDBC job store.** Офіційну схему Quartz для MySQL InnoDB (`tables_mysql_innodb.sql` з jar-файлу
Quartz 2.5.2) додано як changeset v4 Liquibase (`db/changelog/sql/quartz-tables-mysql.sql`). У
`application.yml` задано `spring.quartz.job-store-type: jdbc` і `jdbc.initialize-schema: never`, тобто
Spring Boot таблиці не створює. Режим кластера ввімкнено, а `overwrite-existing-jobs: true` оновлює
визначення завдань при новому розгортанні замість дублювання.

**Оголошення в одному місці.** `QuartzJobsConfig` (`@Configuration`) містить біни `JobDetail` і `Trigger`
обох завдань. Кожне завдання й тригер мають назву та групу (`fleet-maintenance`, `fleet-reporting`), а
тригери прив'язані до завдань через `forJob`, тобто через `JobKey`.

**Параметри.** Значення за замовчуванням задано в `JobDetail`, місячний тригер перевизначає лише
`retentionDays`. Завдання читає `getMergedJobDataMap()`, де, як у Quartz, значення тригера мають пріоритет,
а `batchSize` лишається з `JobDetail`.

**Легкі завдання.** Кожне завдання лише читає параметри й робить один виклик сервісу
(`AuditRetentionService.purgeOlderThan`, `FlightStatsService.recalculate`). Бізнес-логіка й межа транзакції
(`@Transactional`) знаходяться в методах сервісів.

**Невідповідність параметрів.** `JobParameters.requirePositiveInt` кидає `IllegalStateException` з назвою
ключа, якщо ключ відсутній, написаний з помилкою, не є числом або не більший за 0. Сервіс у такому разі
не викликається.

**Заборона паралельного виконання.** Обидва класи мають `@DisallowConcurrentExecution`, тому наступний
запуск чекає завершення попереднього.

**Misfire.** Нічний тригер пропускає пропущений запуск (`DO_NOTHING`), місячний виконується один раз
одразу (`FIRE_AND_PROCEED`), а простий тригер статистики переходить на наступний запуск
(`NEXT_WITH_REMAINING_COUNT`).

**Часовий пояс.** Cron-тригери отримують `TimeZone` з властивості `fleet.scheduling.time-zone`
(`Europe/Kyiv`) і не залежать від пояса сервера. Невідомий ідентифікатор Quartz замінює на `GMT`.

**Ідемпотентність.** Очищення видаляє лише записи, старші за межу, тому повторний запуск нічого не видаляє.
Статистика рахується за вікно з цілих днів і записується лише тоді, коли значення змінились, тож другий
запуск поспіль нічого не змінює.

**Стратегія при збої.** Обрано фіксацію помилки з очікуванням наступного запуску: `JobFailures` пише в лог
завдання, тригер і час наступного запуску та повертає `JobExecutionException` з
`refireImmediately = false`. Тригери не знімаються з розкладу, нескінченного циклу немає.

**Керування.** `GET /api/v1/scheduler/jobs` показує завдання з параметрами, тригерами, станом і часом
наступного запуску прямо з БД, а `POST /api/v1/scheduler/jobs/{group}/{name}/run` запускає завдання
негайно. Обидва ендпоінти доступні лише ADMIN. У колекції `http/fpv-fleet.http` додано розділ 15.

### Тестування

Unit-тести перевіряють прив'язку тригерів через `JobKey`, назви й групи, об'єднання `JobDataMap`
(тригер перевизначає, решта ключів з `JobDetail`), інструкції misfire, часовий пояс і заміну невідомого
пояса на `GMT`, `@DisallowConcurrentExecution`, явну помилку при відсутньому ключі та поведінку при збої
сервісу (один виклик, без повторного запуску).

Інтеграційний тест `QuartzSchemaAndIdempotencyIT` запускає MySQL 8.4 у Testcontainers, застосовує всі
changeset'и Liquibase, перевіряє наявність усіх 11 таблиць `QRTZ_*` і двічі поспіль запускає логіку обох
завдань на тих самих даних: другий запуск нічого не змінює. Інтеграційні тести виконуються в
`./mvnw verify` через failsafe і пропускаються, якщо Docker недоступний.

Усього 301 unit-тест і 3 інтеграційні тести, покриття рядків 94%.

### Висновок

Регулярні задачі винесено в Quartz із JDBC-сховищем, схема якого керується Liquibase. Розклад зберігається
в БД і переживає перезапуск, завдання легкі й ідемпотентні, а параметри, misfire, часовий пояс і поведінка
при збої задані явно та перевірені тестами.

## Лабораторна робота №7. Multi-module Maven

**Завдання:** розділити застосунок на незалежні сервіси в одному репозиторії з єдиним процесом збірки,
щоб кожен сервіс можна було запускати, тестувати й розгортати окремо.

### Структура

```
Back-end java/
  pom.xml                  батьківський POM, packaging pom
  common/                  спільні об'єкти (DTO), без main і без Spring Boot
  fleet-service/           пілоти, дрони, обладнання, журнали польотів, UI, Quartz; порт 8080
  maintenance-service/     облік обслуговування дронів; порт 8082
  compose.yml              інфраструктура (Keycloak)
```

**fleet-service** містить увесь код лабораторних 1–6. **maintenance-service** відповідає за окрему
предметну частину: наліт кожного дрона з моменту останнього обслуговування, ознаку «потрібне
обслуговування» (межа `maintenance.service-interval-minutes`, 600 хв) і списання дрона. Він має власну базу
`fpv_maintenance` зі своїми міграціями Liquibase і REST API `/api/v1/maintenance/drones`, захищений тим самим
Keycloak (`GET` для ADMIN і PILOT, обслуговування лише ADMIN).

### Виконання сценаріїв

**Сценарій 1. Кореневий POM.** `pom.xml` має `<packaging>pom</packaging>` і секцію `<modules>` з `common`,
`fleet-service` і `maintenance-service`. Елемент `<parent>` кожного модуля вказує на `fpv-fleet-parent`
через `relativePath ../pom.xml`. Команда `./mvnw verify` з кореня збирає й тестує всі модулі.

**Сценарій 2. Спільні залежності.** Lombok і `spring-boot-starter-test`, які потрібні всім модулям,
оголошено лише в `<dependencies>` кореневого POM. У кореневому POM також зібрано спільні елементи:
версії в `<dependencyManagement>` (модуль `common`, MapStruct), налаштування компілятора з
annotation processors, а в `<pluginManagement>` конфігурацію JaCoCo з порогом 60% і failsafe.

**Сценарій 3. Окремий сервіс.** Кожен сервіс має власний головний клас (`FleetServiceApplication`,
`MaintenanceServiceApplication`), власний `application.yml` з різними портами (`8080` і `8082`, можна
перевизначити змінною `SERVER_PORT`), власні тести, `Dockerfile` і плагін `spring-boot-maven-plugin`,
оголошений саме в POM-файлі модуля.

**Сценарій 4. Незалежність сервісів.** `./mvnw dependency:tree -pl fleet-service,maintenance-service`
показує, що жоден сервіс не залежить від іншого. Обидва залежать лише від `common`, який містить виключно
спільні об'єкти, наразі `ErrorResponse`, тобто однаковий формат помилки API обох сервісів.

### Запуск

```
docker compose up -d
./mvnw -pl fleet-service spring-boot:run
./mvnw -pl maintenance-service spring-boot:run
```

Образи збираються після `./mvnw package`, наприклад `docker build -t fpv/fleet-service fleet-service`.

### Тестування

Тести кожного модуля запускаються незалежно (`./mvnw -pl maintenance-service verify`) або разом з кореня.
Поріг покриття 60% перевіряється в кожному модулі окремо.

### Висновок

Застосунок розділено на два незалежні сервіси та бібліотеку спільних DTO з єдиним батьківським POM.
Сервіси мають власні точки входу, конфігурацію, порти, бази даних, тести й Docker-образи і не залежать
один від одного.

## Лабораторна робота №8. Message brokers

**Завдання:** зв'язати два сервіси через брокер повідомлень, щоб відправник не чекав на отримувача, а
жодна подія не губилась, навіть якщо отримувач тимчасово недоступний.

Брокер: **RabbitMQ 4.1** (`compose.yml`, консоль керування http://localhost:15672, `guest/guest`).

### Бізнес-дії та реакція

| Дія у fleet-service | Подія (routing key) | Що робить maintenance-service |
|---|---|---|
| Реєстрація дрона `POST /api/v1/drones` | `DroneRegisteredEvent` (`drone.registered`) | створює запис обслуговування дрона |
| Новий журнал польоту `POST /api/v1/flight-logs` | `FlightLoggedEvent` (`flight.logged`) | додає хвилини польоту до нальоту з моменту обслуговування |
| Видалення дрона `DELETE /api/v1/drones/{id}` | `DroneDecommissionedEvent` (`drone.decommissioned`) | позначає дрон як списаний |

Результат видно через `GET http://localhost:8082/api/v1/maintenance/drones/{droneId}`: наліт, кількість
польотів, хвилини до обслуговування, ознака `serviceDue` і стан `ACTIVE`/`DECOMMISSIONED`.

Події описано як record-класи в модулі `common` (`com.example.fpvfleet.common.event`) і серіалізуються в
JSON через `JacksonJsonMessageConverter`. fleet-service публікує їх у durable topic exchange
`fleet.events`, maintenance-service слухає три durable черги `maintenance.*`, прив'язані до exchange за
routing key.

### Виконання сценаріїв

**Сценарій 1. Одна дія, одна подія, видимий результат.** `DroneService` і `FlightLogService` після
збереження публікують подію через `ApplicationEventPublisher`, а `FleetEventRelay` відправляє її в RabbitMQ.
`FleetEventsListener` у maintenance-service передає подію в `FleetEventHandler`, який оновлює таблицю
`drone_maintenance`. Перевірено наживо: після створення дрона й польоту на 35 хв запис обслуговування
показує `totalFlightMinutes: 35`, `flightsSinceService: 1`.

**Сценарій 2. Публікація лише після коміту.** Методи `FleetEventRelay` позначені
`@TransactionalEventListener(phase = AFTER_COMMIT)`, тому повідомлення відправляється тільки після успішного
коміту транзакції сервісу. Якщо дія падає з помилкою або транзакція відкочується, подія не публікується.
Це перевіряє `PublishAfterCommitIT` (MySQL у Testcontainers): успішне створення дає рівно одну подію, а
створення дрона всередині транзакції, яка потім відкочується, і створення з неіснуючим пілотом не дають
жодної.

**Сценарій 3. Без HTTP і без чужих класів.** У цьому процесі сервіси не викликають один одного по HTTP.
maintenance-service залежить лише від `common` (`./mvnw dependency:tree -pl maintenance-service`), класів
fleet-service він не бачить.

**Сценарій 4. Споживач зупинений.** Черги, exchange і повідомлення durable (`deliveryMode PERSISTENT`), дані
RabbitMQ зберігаються у volume. Перевірено наживо: при зупиненому maintenance-service два нові польоти
отримали відповідь 201, у черзі `maintenance.flight-logged` лежало 2 повідомлення, після запуску
maintenance-service обидва оброблено (наліт 35 + 20 + 40 = 95 хв, черга порожня). Повідомлення, які не
вдалося обробити після 3 спроб, потрапляють у `maintenance.dead-letters`, а не зникають і не зациклюються.

**Сценарій 5. Повторна подія.** Кожна подія має `eventId` (UUID). `FleetEventHandler` в одній транзакції
застосовує зміну і записує `eventId` у таблицю `processed_events`; якщо такий `eventId` уже є, подія
пропускається. `FleetEventHandlerTest` надсилає ту саму подію двічі й перевіряє, що наліт і кількість
польотів після другої обробки такі самі, як після першої, а дві різні події враховуються обидві.

**Сценарій 6. Адреса брокера.** `spring.rabbitmq.host: ${RABBITMQ_HOST:localhost}`: з IDE сервіси
використовують `localhost`, а в `compose.yml` для контейнерів задано `RABBITMQ_HOST: rabbitmq`, тобто ім'я
сервісу.

### Запуск

З IDE (інфраструктура в Docker, сервіси локально):

```
docker compose up -d
./mvnw -pl fleet-service spring-boot:run
./mvnw -pl maintenance-service spring-boot:run
```

Усе в Docker (додатково MySQL у контейнері на порту 3307):

```
./mvnw package -DskipTests
docker compose --profile apps up -d --build
```

У колекції `http/fpv-fleet.http` додано розділ 16.

### Висновок

fleet-service і maintenance-service обмінюються подіями через RabbitMQ без прямих HTTP-викликів. Події
публікуються лише після коміту, не губляться при зупиненому споживачі й обробляються ідемпотентно.

## Лабораторна робота №9. Interservice communication

**Завдання:** дати fleet-service доступ до даних maintenance-service через компактний клієнт по HTTP або
gRPC так, щоб решта коду не залежала від способу виклику, а повільний чи відсутній сервіс не підвішував
систему.

### Бізнес-дії

| Дія у fleet-service | Порт (інтерфейс) | Дані maintenance-service |
|---|---|---|
| Запис польоту `POST /api/v1/flight-logs`: дрон, якому потрібне ТО або списаний, не допускається (409) | `AirworthinessCheck` | придатність дрона до польоту |
| Стан обслуговування дрона `GET /api/v1/drones/{id}/maintenance` | `MaintenanceStatusLookup` | наліт, хвилини до ТО, ознака `serviceDue` |
| Список дронів на ТО `GET /api/v1/drones/service-due` | `ServiceDueLookup` | дрони, яким потрібне обслуговування |

Порти знаходяться в пакеті `com.example.fpvfleet.maintenance`. Їх використовують `FlightLogService` і
`DroneMaintenanceService`/`DroneMaintenanceController`; ці класи нічого не знають про HTTP чи gRPC.

### Виконання завдань

**1. Декларативний HTTP-клієнт.** `MaintenanceHttpApi` описано анотаціями `@HttpExchange` і `@GetExchange`
Spring Framework, реалізацію створює `HttpServiceProxyFactory` поверх `RestClient`. maintenance-service надає
для цього ендпоінти `/internal/v1/maintenance/...`.

**2. Порти.** `MaintenanceStatusLookup`, `AirworthinessCheck` і `ServiceDueLookup`; спільний інтерфейс
`MaintenanceClient` об'єднує їх для адаптерів.

**3. Контракт gRPC.** Один файл `common/src/main/protobuf/maintenance.proto` у модулі `common`, від якого
залежать обидва сервіси. Він описує повідомлення і сервіс `MaintenanceQuery` з методами `GetStatus`,
`CheckAirworthiness`, `ListServiceDue`. Java-класи генерує `protobuf-maven-plugin` у `target` під час
збірки, у репозиторії їх немає.

**4. gRPC-сервер у maintenance-service.** `GrpcServerLifecycle` реалізує `SmartLifecycle`: стартує й
зупиняється разом із застосунком. Бін створюється лише при `maintenance.grpc.server.enabled=true`
(за замовчуванням `false`), порт береться з `maintenance.grpc.server.port` (9092). Якщо запису немає,
`MaintenanceGrpcService` повертає статус `NOT_FOUND`.

**5. gRPC-клієнт.** `GrpcMaintenanceAdapter` реалізує той самий `MaintenanceClient`. Адреса каналу береться з
`maintenance.client.grpc.target`, а для кожного виклику ставиться `withDeadlineAfter` з
`maintenance.client.grpc.deadline`.

**6. Вибір адаптера.** `maintenance.client.transport` має тип enum (`http` або `grpc`). Невідоме значення,
наприклад `soap`, зупиняє застосунок під час запуску з повідомленням «Failed to bind properties under
'maintenance.client.transport'», відсутнє значення також дає явну помилку.

**7. Конфігурація адрес.** `base-url` і `target` мають значення за замовчуванням для локального запуску
(`http://localhost:8082`, `localhost:9092`) і перевизначаються змінними `MAINTENANCE_HTTP_URL`,
`MAINTENANCE_GRPC_TARGET`, `MAINTENANCE_TRANSPORT`; у `compose.yml` це імена сервісів.

**8. Тайм-аути.** Для HTTP явно задано `connect-timeout: 2s` і `read-timeout: 3s` (`JdkClientHttpRequestFactory`),
для gRPC `deadline: 2s`.

**9. Обробка помилок.** Обидва адаптери перетворюють «не знайдено» (HTTP 404, gRPC `NOT_FOUND`) на
`MaintenanceDataNotFoundException`, а відмову з'єднання, тайм-аут, `deadline`, 5xx чи будь-який інший статус
на `MaintenanceUnavailableException`. `GlobalExceptionHandler` повертає 404 і 503. Решта коду не бачить
`RestClientException` чи `StatusRuntimeException`.

### Перевірка

Тести адаптерів працюють зі справжніми серверами: `HttpMaintenanceAdapterTest` піднімає вбудований
`HttpServer` (200, 404, 500, відповідь довша за read-timeout, закритий порт), `GrpcMaintenanceAdapterTest`
використовує in-process gRPC-сервер (OK, `NOT_FOUND`, `UNAVAILABLE`, `INTERNAL`, перевищення deadline).
`MaintenanceClientConfigTest` перевіряє вибір адаптера і падіння старту при невідомому значенні,
`GrpcServerTest` запускає gRPC-сервер на Netty і викликає його по мережі.

Наживо перевірено обидва транспорти: після польоту на 610 хв дрон потрапляє в список на ТО, наступний
політ отримує 409, при зупиненому maintenance-service обидва адаптери повертають 503.

У колекції `http/fpv-fleet.http` додано розділ 17.

### Висновок

fleet-service отримує дані maintenance-service через власні порти. HTTP- і gRPC-адаптери взаємозамінні й
обираються властивістю, тайм-аути задані явно, а помилки обох протоколів зведено до двох власних винятків
з відповідями 404 і 503.

## Лабораторна робота №10. Resilience

**Завдання:** зробити виклик fleet-service до maintenance-service стійким до ненадійного чи відсутнього
сервісу, захистити створення об'єкта від повторних запитів і гарантувати, що заплановане завдання
виконується лише на одному інстансі.

### 1. Resilience4j

Бібліотека `resilience4j-spring-boot4` 2.4.0.

**Декоратор порту.** `ResilientMaintenanceClient` (`maintenance.resilience`) реалізує той самий
`MaintenanceClient`, що й адаптери з лабораторної №9, огортає вибраний адаптер (бін `maintenanceClient`) і
позначений `@Primary`. Анотації `@Retry` і `@CircuitBreaker` стоять лише на ньому, тому `FlightLogService`,
`DroneMaintenanceService` і контролери не змінились і типів Resilience4j не бачать.

**Retry.** Повторює лише `MaintenanceUnavailableException` (відмова з'єднання, тайм-аут, 5xx), тобто
тимчасові помилки. `MaintenanceDataNotFoundException` і відмову вимикача не повторює. 3 спроби з
експоненційною паузою 300 і 600 мс.

**Circuit Breaker.** Вікно з 10 викликів, мінімум 4 виклики, поріг 50% збоїв. Розімкнений вимикач 15 с
відхиляє виклики, не звертаючись до maintenance-service, потім пропускає 2 пробні виклики і замикається,
якщо вони успішні. «Не знайдено» збоєм не вважається (`ignore-exceptions`).

**Fallback.** Методи `...Rejected` спрацьовують лише на `CallNotPermittedException` і кидають власний
`MaintenanceCircuitOpenException`, окремий від звичайної недоступності. `GlobalExceptionHandler` повертає
503 з поясненням, що вимикач розімкнено і запит до сервісу не надсилався.

**Конфігурація.** Усі числа знаходяться в `application.yml` у розділі `resilience4j` (кількість спроб,
пауза, множник, розмір вікна, мінімум викликів, поріг, тривалість розімкнення, кількість пробних викликів).

**Логи.** `ResilienceEventLogging` реєструє слухачів подій: окремий запис для кожної повторної спроби
(номер, пауза, причина), для вичерпаних спроб і для кожної зміни стану вимикача.

Перевірено наживо при зупиненому maintenance-service:

```
RETRY maintenance: повторна спроба 1 через 300 мс, причина: Сервіс обслуговування недоступний по HTTP
RETRY maintenance: повторна спроба 2 через 600 мс, причина: Сервіс обслуговування недоступний по HTTP
RETRY maintenance: усі 3 спроби невдалі
CIRCUIT BREAKER maintenance: стан змінено з CLOSED на OPEN
CIRCUIT BREAKER maintenance: виклик відхилено, вимикач розімкнено
```

### 2. Ключ ідемпотентності

`POST /api/v1/flight-logs` приймає заголовок `Idempotency-Key`. Логіку реалізує `IdempotencyFilter`
(пакет `idempotency`), він працює після Spring Security, тож знає користувача.

- Перший запит із ключем обробляється, а статус, тип і тіло відповіді зберігаються в таблиці
  `idempotency_records` (changeset v6).
- Повторний запит з тим самим ключем отримує збережену відповідь із заголовком `Idempotency-Replayed: true`,
  новий журнал польоту не створюється.
- Ключ прив'язаний до користувача: унікальне обмеження `(username, idempotency_key)`, тому однаковий ключ від
  `pilot` і `admin` дає два окремі записи.
- Відповіді 5xx не зберігаються, запис видаляється, тож клієнт може повторити запит. Відповіді 4xx (наприклад,
  409 «дрон не допущено») зберігаються.
- Запит без заголовка обробляється звично.
- Додатково: той самий ключ з іншим тілом запиту дає 422, а повтор, поки перший запит ще виконується, дає 409.

### 3. ShedLock

У maintenance-service метод `ServiceDueReminderTask.remind()` позначено `@Scheduled` (кожні 20 с) і
`@SchedulerLock` (`lockAtMostFor` 1 хв, `lockAtLeastFor` 15 с, значення з `application.yml`). Блокування
зберігається в таблиці `shedlock` (changeset `maintenance-3`) через `JdbcTemplateLockProvider` з часом БД.
Кожен запуск записується в `scheduled_task_runs` з ідентифікатором інстансу (`GET
/api/v1/maintenance/reminder-runs`).

Запуск двох інстансів:

```
INSTANCE_ID=instance-A java -jar maintenance-service/target/maintenance-service-0.0.1-SNAPSHOT.jar
INSTANCE_ID=instance-B SERVER_PORT=8083 java -jar maintenance-service/target/maintenance-service-0.0.1-SNAPSHOT.jar
```

Результат за хвилину: на кожен момент запуску рівно один запис (instance-A, instance-B, instance-A,
instance-A), другий інстанс у ту саму секунду блокування не отримав.

### Тестування

`ResilientMaintenanceClientTest` піднімає Spring-контекст з AOP і автоконфігурацією Resilience4j та
перевіряє: повтор тимчасової помилки до успіху, відсутність повторів і збоїв вимикача для «не знайдено»,
розмикання й відмову без виклику сервісу, перехід у HALF_OPEN і замикання після успішних пробних викликів.
`IdempotencyFilterTest` перевіряє збереження й повтор відповіді, окремі ключі різних користувачів,
незбережені 5xx, 422, 409 і 400. `ServiceDueReminderTest` перевіряє запис запуску та налаштування ShedLock.

У колекції `http/fpv-fleet.http` додано розділ 18.

### Висновок

Виклики до maintenance-service захищено повторами та автоматичним вимикачем у декораторі порту, тому решта
коду не змінилась. Повторні POST-запити з ключем ідемпотентності не створюють дублікатів, а заплановане
завдання виконується лише на одному інстансі завдяки блокуванню в БД.

## Лабораторна робота №11. Auditing

Мета: фіксувати, хто і коли створив або змінив дані, зберігати історію версій сутностей і виконувати
пакетний імпорт CSV зі звітом про результат.

### 1. Поля аудиту

Pilot, Drone і Equipment успадковують `@MappedSuperclass Auditable` з полями `createdAt`, `createdBy`,
`updatedAt`, `updatedBy` (`@CreatedDate`, `@CreatedBy`, `@LastModifiedDate`, `@LastModifiedBy`).
`AuditingConfig` вмикає `@EnableJpaAuditing`. `AuditorAware` бере ім'я з `SecurityContext`, а якщо
користувача немає (анонімний запит, Quartz-завдання, міграція), повертає `system`. Час береться з
`Clock` застосунку, тому його можна підмінити в тестах. Колонки додано changeset 7, наявні рядки
отримали `created_by = migration`.

### 2. Історія змін (Envers)

Ці сутності позначено `@Audited`. Кожна транзакція створює ревізію в `revinfo` з власним полем
`username` (`FleetRevision` + `FleetRevisionListener`), а знімки рядків зберігаються в `pilots_aud`,
`drones_aud`, `equipment_aud` (changeset 8, `revtype` 0/1/2 = ADD/MOD/DEL).

`updatedAt` і `updatedBy` позначено `@NotAudited`. Автор і час кожної версії вже записані в ревізії,
тому копіювати їх у кожен знімок немає сенсу, а без них таблиці історії не дублюють ці дані. Колекції
пілота (`drones`, `equipment`, `flightLogs`) теж `@NotAudited`: зміни дронів і спорядження мають власну
історію з `pilot_id`.

`GET /api/v1/history/{pilots|drones|equipment}/{id}` (лише ADMIN) повертає всі ревізії з номером, типом,
автором, часом і знімком полів. Невідомий тип дає 400, сутність без історії дає 404.

### 3. Пакетний імпорт спорядження (Spring Batch)

Job `equipmentImportJob` має один chunk-крок `equipmentImportStep`.

- Reader: `FlatFileItemReader` з власним `EquipmentLineMapper`, який зберігає номер рядка.
- Processor `EquipmentImportProcessor` створює нове спорядження, оновлює тип наявного (пошук за пілотом
  і назвою) або повертає `null`, якщо нічого не змінилось. Такий рядок рахується у `filterCount`.
- Writer: `saveAll` для всього chunk.
- Розмір chunk і ліміт пропусків задаються в `fleet.import.chunk-size` і `fleet.import.skip-limit`
  (змінні `FLEET_IMPORT_CHUNK_SIZE`, `FLEET_IMPORT_SKIP_LIMIT`).
- Пропускаються `FlatFileParseException` (неправильна кількість колонок) і `ImportValidationException`
  (невідомий пілот, порожні поля). `ImportSkipLogger` пише в лог номер рядка й причину. Після перевищення
  ліміту запуск отримує статус FAILED.
- `ImportIdentityListener` ставить на час кроку власну ідентичність `csv-import`. Тому `created_by`,
  `updated_by` і автор ревізії Envers показують, що зміни зробив імпорт, а не `system`.
- Запуск асинхронний через окремий `TaskExecutorJobOperator`.

REST (лише ADMIN):

- `POST /api/v1/imports/equipment?file=equipment-sample.csv` повертає 202, `id` запуску і заголовок `Location`.
- `GET /api/v1/imports/{id}` повертає статус, час і лічильники read/write/filter/skip, а для FAILED ще й причину.
- Повторний запуск того самого файлу з тим самим вмістом повертає 409: ідентифікуючий параметр
  `checksum` (ім'я + SHA-256) дає той самий JobInstance. Змінений вміст створює новий запуск, а
  `force=true` додає параметр `run.id` і запускає імпорт ще раз.
- Файл шукається лише в каталозі `fleet.import.directory` (`FLEET_IMPORT_DIR`, типово `imports`).
  Ім'я перевіряється регулярним виразом (латиниця, цифри, `.`, `_`, `-`, розширення `.csv`), а
  нормалізований шлях має лежати безпосередньо в цьому каталозі. Тому `../../pom.xml` дає 400, а
  відсутній файл дає 404.

Таблиці Spring Batch створює Liquibase (changeset 9, скрипт `sql/spring-batch-mysql.sql`), тому
`spring.batch.jdbc.initialize-schema: never`, а `spring.batch.job.enabled: false` не дає запускати
job під час старту.

Зразок `fleet-service/imports/equipment-sample.csv` містить коректні рядки, невідомого пілота, порожню
назву і зламаний рядок. Замініть `pilot` на ім'я наявного пілота.

### Перевірка

Результат живого запуску:

- Перший імпорт: прочитано 6, записано 4, пропущено 3 (рядки 5, 6, 7 з причинами в лозі).
- Повтор: 409.
- Після зміни типу одного рядка: записано 1, без змін 3.
- `force=true`: записано 0, без змін 4.
- Файл з 12 невідомими пілотами: FAILED після 10 пропусків.
- Path traversal: 400. Пілот: 403.
- Історія TX16S: ADD і MOD від `csv-import`.
- Пілот, створений через REST: `created_by` і автор ревізії `admin`.

### Тестування

- Юніт-тести: `EquipmentLineMapperTest`, `EquipmentImportProcessorTest` (створення, оновлення, фільтр,
  валідація), `EquipmentImportServiceTest` (параметри ідентичності, force, 409, path traversal, 404,
  checksum, лічильники статусу), `ImportListenersTest`, `CurrentAuditorTest`.
- `AuditingHistoryIT` (Testcontainers MySQL, схема з Liquibase і `ddl-auto=validate`) перевіряє
  заповнення полів аудиту, fallback `system` і ревізії ADD/MOD/DEL з авторами.

У колекції `http/fpv-fleet.http` додано розділ 19.

### Висновок

Кожен запис тепер має автора й час створення та зміни, а Envers зберігає повну історію версій з автором
ревізії. Пакетний імпорт обробляє файл частинами, пропускає й журналює погані рядки, повідомляє точні
лічильники, не імпортує той самий файл двічі без явного `force` і не читає файли поза каталогом імпорту.

## Лабораторна робота №12. Reporting

Мета: видавати пілотові PDF-документ про його польоти, адміністраторові давати PDF-реєстр і CSV-вивантаження
та не допускати, щоб великий звіт зупинив сервіс.

### 1. Бібліотеки

Перед стартом версії перевірено на Maven Central (`maven-metadata.xml`):

- `io.github.openhtmltopdf:openhtmltopdf-pdfbox` 1.1.117;
- `org.freemarker:freemarker` 2.3.35. Spring Boot 4.1.1 керує версією 2.3.34, тому її перевизначено
  властивістю `freemarker.version` у кореневому `pom.xml`.

FreeMarker підключено без стартера, власним `Configuration`, щоб він не конфліктував з Thymeleaf-інтерфейсом.

### 2. Шаблони

Шаблони лежать у `fleet-service/src/main/resources/reports/templates`:

- `statement.ftlh`: виписка польотів (шапка з пілотом, періодом і тарифом, таблиця рядків, підсумок зі
  знижкою);
- `drones.ftlh`: адміністративний реєстр дронів;
- `styles.ftlh`: спільні стилі, які обидва шаблони підключають через `<#include "styles.ftlh">`.

Тут же визначено поля сторінки, колонтитули й номер сторінки
(`counter(page)` / `counter(pages)`), а заголовок таблиці повторюється на кожній сторінці завдяки
`-fs-table-paginate: paginate` і `display: table-header-group`. Розширення `.ftlh` вмикає HTML-екранування,
тому `<`, `&` і лапки в даних не ламають розмітку.

### 3. DTO замість entity

Шаблони отримують лише record-и `StatementDocument` / `StatementLine` і `DroneListDocument` /
`DroneListRow`, у яких усі значення вже є рядками. `StatementCalculator` обчислює в Java:

- суму рядка (`BigDecimal`, тариф `fleet.reports.rate-per-minute`);
- разом, знижку `discount-percent` від `discount-threshold-minutes` хвилин з округленням HALF_UP і суму до сплати;
- формат грошей `uk-UA` з нерозривним пробілом перед валютою;
- дати в часовому поясі `fleet.reports.time-zone` (Europe/Kyiv).

Межі періоду переводяться з поясу звіту в пояс зберігання, тому політ 31.10 о 22:30 UTC потрапляє в
листопад, як і за київським часом.

### 4. Кирилиця

Вільний шрифт DejaVu Sans (звичайний і жирний, ліцензія поруч) вбудовано в
`resources/reports/fonts` і передано в openhtmltopdf із підмножиною гліфів. Бін `ReportFonts` під час старту
читає обидва файли, створює з них `java.awt.Font` і перевіряє `canDisplayUpTo` на рядку з `ЇїІіЄєҐґ№`.
Якщо файлу немає або він пошкоджений, контекст не піднімається. У лозі старту:
`Шрифт DejaVu Sans для PDF завантажено (2 накреслення), кирилиця підтримується`.

### 5. Адміністративний звіт

`GET /api/v1/reports/drones.pdf` (лише ADMIN) спочатку рахує записи. Якщо їх більше за
`fleet.reports.max-rows` (`FLEET_REPORT_MAX_ROWS`, типово 500), відповідає 422 з поясненням: «Звіт містить
2 записів, а дозволено не більше 1. Звузьте вибірку або скористайтеся CSV-експортом». У звіті є номери
сторінок «Сторінка N з M» і заголовок таблиці на кожній сторінці.

`GET /api/v1/reports/flight-logs.csv` (лише ADMIN) віддає `StreamingResponseBody`. Записи читаються
сторінками по `csv-page-size` (keyset за id, кожна сторінка в окремій короткій транзакції) і одразу
пишуться у відповідь, тому пам'ять не росте разом з кількістю польотів. Файл починається з UTF-8 BOM,
щоб Excel правильно показав кирилицю. Поля з комами й лапками беруться в лапки, а значення, що
починаються з `= + - @`, отримують префікс `'` (захист від CSV-ін'єкції формул).

### 6. Жодних напівпорожніх документів

`PdfRenderer` спочатку повністю обробляє шаблон у рядок (`RETHROW_HANDLER`), потім рендерить PDF у
`ByteArrayOutputStream`, і лише готовий масив байтів потрапляє у відповідь. Будь-яка помилка шаблону чи
рендерингу перетворюється на `ReportGenerationException`, а клієнт отримує JSON 500 «Не вдалося
сформувати PDF-документ», а не файл.

### 7–8. Збережений ідемпотентний документ

`GET /api/v1/reports/pilots/{id}/monthly/{yyyy-MM}.pdf` формує місячну виписку лише за завершений місяць
(за поточний 400), бо тільки такий документ більше не змінюється. Перший запит рендерить PDF і зберігає
його в таблиці `generated_documents` (changeset 10) з унікальним ключем
`monthly-statement:{pilotId}:{month}`, SHA-256, автором і часом. Кожен наступний запит повертає збережені
байти без рендерингу. У заголовках відповіді є `X-Document-Source: generated|stored`,
`X-Document-Sha256` і `ETag`. Якщо два запити прийдуть одночасно, унікальний ключ не дасть зберегти
другу копію, і другий запит поверне першу.

Перевірка після перезапуску:

1. Перший запит: `X-Document-Source: generated`, sha256 `30aec08e…`.
2. Перезапуск застосунку.
3. Той самий запит: `X-Document-Source: stored`, той самий sha256. Файл побайтово збігається з першим
   (`cmp`), хоча між запусками змінилися стилі шаблону, тобто документ не генерувався заново.

Документ пілота (`/pilots/{id}/statement.pdf` і `/monthly/...`) доступний самому пілотові та ADMIN,
іншим повертається 403.

### Тестування

- `PdfRendererTest`: справжній PDF з кирилицею й екранованими символами (текст витягується PDFBox),
  150 рядків на кількох сторінках з номером «Сторінка N з M» і заголовком таблиці на кожній, помилка
  шаблону й помилка рендерингу дають виняток, а не документ.
- `ReportFontsTest`: наявність шрифтів, відсутній і пошкоджений файл зупиняють старт.
- `StatementCalculatorTest`: суми, знижка з округленням, пояс, межі періоду, порожній період.
- `ReportServicesTest`: період, доступ, ліміт рядків, збережений документ без рендерингу, заборона поточного
  місяця, гонка двох запитів.
- `FlightLogCsvExporterTest`: потокова вибірка сторінками, BOM, екранування, захист від формул.

У колекції `http/fpv-fleet.http` додано розділ 20.

### Висновок

Документи формуються з окремих DTO, а розрахунки й форматування виконуються в Java. Шаблон лише
розкладає готові значення. Кирилиця гарантовано читається, бо шрифт вбудовано й перевірено під час
старту. Великі вибірки обмежено для PDF і віддаються потоком у CSV. Помилка ніколи не повертає зламаний
файл, а підсумковий місячний документ генерується один раз і після перезапуску повертається з бази.
