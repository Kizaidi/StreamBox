package service;

import exceptions.InvalidSubscriptionException;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import model.FamilySubscription;
import model.Option;
import model.PromoCode;
import model.Subscription;
import model.UserSubscription;
import net.datafaker.Faker;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * ЭТАП 3. Генератор тестовых данных на библиотеке Datafaker.
 * <p>
 * Вместо 2–3 объектов, созданных руками в Main, генерируется 50+ уникальных
 * клиентов с реалистичными именами, настоящими форматами e-mail
 * ({@code faker.internet().emailAddress()}) и случайным набором опций.
 * <p>
 * ВАЖНО (критерий безопасности): Datafaker предназначен только для тестовых
 * и демонстрационных данных. Генерировать им реальные персональные данные (PII)
 * для продакшн-систем нельзя.
 */
@Slf4j
@Getter
public class SubscriptionGenerator {

    /** Faker с русской локалью — для реалистичных имён. */
    private final Faker ruFaker = createRuFaker();

    /** Faker с английской локалью — для корректных латинских e-mail и логинов. */
    private final Faker enFaker = new Faker(Locale.ENGLISH);

    /** Каталог тарифов: название + базовая цена. */
    private static final List<Plan> PLANS = List.of(
            new Plan("BASIC", 299.0),
            new Plan("STANDARD", 549.0),
            new Plan("PREMIUM", 899.0),
            new Plan("FAMILY", 699.0)
    );

    /** Каталог дополнительных опций. */
    private static final List<Option> OPTION_CATALOG = List.of(
            new Option("4K", 199.0),
            new Option("Мультирум", 149.0),
            new Option("Спорт", 299.0),
            new Option("Кино", 249.0),
            new Option("Детский", 99.0),
            new Option("Архив передач", 79.0)
    );

    /** Тариф + его базовая цена. */
    private record Plan(String name, double price) {
    }

    /**
     * Генерирует указанное количество уникальных подписок.
     *
     * @param count сколько подписок сгенерировать (по заданию — не менее 50)
     * @return список подписок с уникальными e-mail
     * @throws InvalidSubscriptionException если сгенерированные данные нарушают бизнес-правила
     */
    public List<Subscription> generate(int count) throws InvalidSubscriptionException {
        List<PromoCode> promos = promoCodes();
        Set<String> usedEmails = new LinkedHashSet<>();
        List<Subscription> result = new ArrayList<>(count);

        while (result.size() < count) {
            String email = uniqueEmail(usedEmails);
            Plan plan = PLANS.get(ruFaker.number().numberBetween(0, PLANS.size()));
            String ownerName = fullName();
            List<Option> options = randomOptions();
            // Промокод получает примерно каждый третий клиент
            PromoCode promo = ruFaker.number().numberBetween(0, 3) == 0
                    ? promos.get(ruFaker.number().numberBetween(0, promos.size()))
                    : null;

            Subscription subscription;
            if ("FAMILY".equals(plan.name())) {
                subscription = FamilySubscription.builder()
                        .ownerName(ownerName)
                        .email(email)
                        .planName(plan.name())
                        .baseMonthlyPrice(plan.price())
                        .options(options)
                        .appliedPromo(promo)
                        .extraMembers(ruFaker.number().numberBetween(1, 5))
                        .build();
            } else {
                subscription = UserSubscription.builder()
                        .ownerName(ownerName)
                        .email(email)
                        .planName(plan.name())
                        .baseMonthlyPrice(plan.price())
                        .options(options)
                        .appliedPromo(promo)
                        .annualPayment(ruFaker.number().numberBetween(0, 4) == 0)
                        .build();
            }

            subscription.validate();
            result.add(subscription);
        }

        log.info("Сгенерировано подписок: {}", result.size());
        return result;
    }

    /** Промокоды, которые раздаются сгенерированным клиентам. */
    private List<PromoCode> promoCodes() throws InvalidSubscriptionException {
        return List.of(
                PromoCode.of("NEWYEAR", 20),
                PromoCode.of("STUDENT", 15),
                PromoCode.of("FRIEND", 10),
                PromoCode.of("BLACKFRIDAY", 30)
        );
    }

    /** Случайный уникальный e-mail реального формата. */
    private String uniqueEmail(Set<String> usedEmails) {
        String email = enFaker.internet().emailAddress();
        int attempt = 1;
        while (!usedEmails.add(email)) {
            email = enFaker.internet().emailAddress();
            if (attempt++ > 50) {
                // крайний случай: гарантируем уникальность суффиксом
                email = usedEmails.size() + "." + enFaker.internet().emailAddress();
                usedEmails.add(email);
                break;
            }
        }
        return email;
    }

    /** Случайный набор из 0–3 опций без повторов. */
    private List<Option> randomOptions() {
        int optionsCount = ruFaker.number().numberBetween(0, 4);
        Set<Option> chosen = new LinkedHashSet<>();
        int guard = 0;
        while (chosen.size() < optionsCount && guard++ < 20) {
            chosen.add(OPTION_CATALOG.get(ruFaker.number().numberBetween(0, OPTION_CATALOG.size())));
        }
        return new ArrayList<>(chosen);
    }

    /** Реалистичное ФИО; при отсутствии русских ресурсов локали — английское. */
    private String fullName() {
        try {
            return ruFaker.name().fullName();
        } catch (RuntimeException e) {
            return enFaker.name().fullName();
        }
    }

    /** Создание Faker с русской локалью с безопасным откатом на английскую. */
    private static Faker createRuFaker() {
        try {
            return new Faker(new Locale("ru"));
        } catch (RuntimeException e) {
            return new Faker(Locale.ENGLISH);
        }
    }
}
