# StreamBox — Лабораторная работа №3, часть 2

Lombok + Datafaker + Stream API + жизненный цикл Maven (Java 17+, JUnit 5).

## Как запустить

```bash
# 1. Очистка и прогон модульных тестов
mvn clean test

# 2. Упаковка (в target/ появится streambox-1.0.jar)
mvn package

# 3. Запуск вне IDE из системного терминала
java -jar target/streambox-1.0.jar
```

> **Windows:** перед запуском в `cmd.exe` выполните `chcp 65001`, чтобы русский текст
> выводился корректно (в `Main` вывод уже переключён на UTF-8).

> **Если IntelliJ выдаёт `java: java.lang.ExceptionInInitializerError
> com.sun.tools.javac.code.TypeTag :: UNKNOWN`** — это значит, что версия Lombok старее
> вашей JDK (Lombok работает с внутренними классами компилятора javac). Лечится одной
> строкой в `<properties>`: `<lombok.version>`. Соответствие: 1.18.36 → JDK 23,
> 1.18.38 → JDK 24, 1.18.40 → JDK 25, 1.18.46 → JDK 26. В проекте уже стоит 1.18.46.
> После правки: *Maven → Reload Project* (или `mvn -U clean test`).
>
> Точно так же,
> если Maven не нашёл какую-то версию в репозитории, достаточно поправить одно свойство
> (`<datafaker.version>`, `<junit.version>` и т.д.). В этом и смысл выноса версий
> в `<properties>`: правка в одном месте, а не по всему файлу.
>
> В IntelliJ IDEA должна быть включена галочка
> *Settings → Build, Execution, Deployment → Compiler → Annotation Processors →
> Enable annotation processing* — иначе Lombok не сгенерирует геттеры.

## Структура

```
src/main/java/
  app/Main.java                      — демонстрация всех этапов
  model/Subscription.java            — абстрактная подписка (@SuperBuilder, @Getter, @Setter, @ToString)
  model/UserSubscription.java        — персональная подписка (+ скидка за годовую оплату)
  model/FamilySubscription.java      — семейная подписка (+30% за участника)
  model/Option.java                  — опция (@AllArgsConstructor, @EqualsAndHashCode)
  model/PromoCode.java               — промокод со скидкой (фабричный метод с валидацией)
  exceptions/InvalidSubscriptionException.java   — @StandardException
  exceptions/SubscriptionNotFoundException.java  — @StandardException
  service/Notification.java          — интерфейс оповещения
  service/EmailNotification.java     — @Slf4j вместо System.out.println
  service/SubscriptionGenerator.java — Datafaker: 50 уникальных клиентов
  billing/Billing.java               — HashMap-база + вся аналитика на Stream API
src/main/resources/simplelogger.properties — настройки логгера
src/test/java/
  billing/BillingTest.java                  — 10 тестов (AAA)
  service/SubscriptionGeneratorTest.java    — 2 теста генератора
```

## Соответствие заданию

| Требование | Где реализовано |
|---|---|
| Версии в `<properties>`, ссылки `${...}` | `pom.xml`: `java.version`, `lombok.version`, `datafaker.version`, `junit.version`, `slf4j.version`, версии плагинов |
| Lombok со scope `provided` | `pom.xml` (нужен только на компиляции) |
| Datafaker | `pom.xml` + `service/SubscriptionGenerator.java` |
| Исполняемый JAR с `<mainClass>` | `maven-shade-plugin`, `${main.class}` = `app.Main` (fat-jar: Datafaker и SLF4J внутри архива) |
| Удалены рукописные геттеры/сеттеры/конструкторы | весь пакет `model`, `exceptions`, `billing`, `service` |
| `@Getter`, `@Setter`, `@ToString`, `@AllArgsConstructor`, `@RequiredArgsConstructor` | `model/*`, `billing/Billing.java` |
| `@Builder` для пошаговой сборки | `@SuperBuilder` в иерархии подписок (обычный `@Builder` не видит поля родителя) |
| `@Slf4j` | `service/EmailNotification.java`, `service/SubscriptionGenerator.java`, `billing/Billing.java` |
| 50+ клиентов, реальные e-mail, случайные опции → в HashMap | `SubscriptionGenerator.generate(50)` + `Billing.addAll(...)` |
| Фильтрация VIP: `.filter(...).toList()` | `Billing.findVipClients(double)` |
| Выручка: `.mapToDouble(Subscription::calculateBillingPrice).sum()` | `Billing.calculateTotalRevenue()` |
| Подсчёт тарифа / `Collectors.groupingBy` | `Billing.countByPlan`, `groupByPlan`, `countGroupedByPlan`, `revenueByPlan` |
| Без `for`/`while` в аналитике, ссылки на методы `::` | все методы раздела «Аналитика» в `Billing` |
| JUnit 5, `src/test/java`, AAA, `assertThrows` | `BillingTest` (10 тестов), `SubscriptionGeneratorTest` (2 теста) |
| `PromoCode` восстановлен и используется | `model/PromoCode.java`, применяется в генераторе и в `Main` |
| Git | репозиторий инициализирован, см. `git log` |

## Что спросят на защите

**На каком этапе работает Lombok?** На этапе **компиляции**: это annotation processor,
который достраивает AST и генерирует методы прямо в `.class`-файл. В runtime библиотека
не нужна — поэтому scope `provided`, и поэтому её нет внутри fat-jar.

**Почему `@SuperBuilder`, а не `@Builder`?** Обычный `@Builder` не поддерживает
наследование: билдер наследника не видит поля родителя (`ownerName`, `baseMonthlyPrice`)
и проект не компилируется. `@SuperBuilder` связывает билдеры родителя и наследника
в одну цепочку.

**Зачем `@Slf4j` вместо `System.out.println`?** Вывод можно включать/выключать
настройками (`simplelogger.properties`) без правки кода; логгер сам добавляет время,
уровень и имя класса; подстановка `{}` не склеивает строки, если уровень выключен.

**Почему shade, а не просто `maven-jar-plugin`?** `maven-jar-plugin` прописывает только
`Main-Class`, но не кладёт внутрь зависимости — `java -jar` упал бы с
`NoClassDefFoundError: net/datafaker/Faker`. `maven-shade-plugin` собирает автономный
(fat) JAR, который запускается вне IDE без внешнего classpath.

**Почему Datafaker нельзя использовать в продакшене для PII?** Он генерирует
правдоподобные, но фиктивные данные: для тестов и демо — да, для реальных
персональных данных — нет.
