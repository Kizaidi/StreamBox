package app;

import billing.Billing;
import exceptions.InvalidSubscriptionException;
import exceptions.SubscriptionNotFoundException;
import model.Option;
import model.PromoCode;
import model.Subscription;
import model.UserSubscription;
import service.EmailNotification;
import service.SubscriptionGenerator;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.DoubleSummaryStatistics;
import java.util.List;

/**
 * Точка входа приложения StreamBox.
 * <p>
 * Демонстрирует: генерацию 50 клиентов через Datafaker (ЭТАП 3),
 * аналитику на Stream API (ЭТАП 4), объекты, собранные билдером Lombok (ЭТАП 2),
 * и обработку исключений.
 */
public class Main {

    /** Сколько клиентов генерировать (по заданию — не менее 50). */
    private static final int CLIENTS_TO_GENERATE = 50;

    public static void main(String[] args) {
        // Чтобы русский текст корректно печатался при запуске java -jar из терминала.
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));

        Billing billing = new Billing(new EmailNotification());

        try {
            // ЭТАП 3: наполняем базу HashMap 50 сгенерированными подписками
            SubscriptionGenerator generator = new SubscriptionGenerator();
            List<Subscription> generated = generator.generate(CLIENTS_TO_GENERATE);
            billing.addAll(generated);

            // ЭТАП 2: объект, собранный билдером Lombok по шагам
            UserSubscription vip = UserSubscription.builder()
                    .ownerName("Иван Петров")
                    .email("ivan.petrov@streambox.ru")
                    .planName("PREMIUM")
                    .baseMonthlyPrice(899.0)
                    .appliedPromo(PromoCode.of("STUDENT", 15))
                    .build();
            vip.addOption(new Option("4K", 199.0));
            vip.addOption(new Option("Спорт", 299.0));
            billing.addSubscription(vip);

            printHeader("БАЗА КЛИЕНТОВ");
            System.out.printf("Всего подписок в HashMap: %d%n", billing.size());
            System.out.println("Пример записи (Lombok @ToString):");
            System.out.println("  " + vip);

            printHeader("ЭТАП 4. АНАЛИТИКА ЧЕРЕЗ STREAM API");

            double revenue = billing.calculateTotalRevenue();
            System.out.printf("Общая выручка за месяц: %.2f руб.%n", revenue);

            long premiumCount = billing.countByPlan("PREMIUM");
            System.out.printf("Подписок тарифа PREMIUM: %d%n", premiumCount);

            System.out.printf("Клиентов с промокодом: %.1f%%%n", billing.promoUsagePercent());

            System.out.println("\nКоличество подписок по тарифам (groupingBy + counting):");
            billing.countGroupedByPlan()
                    .forEach((plan, count) -> System.out.printf("  %-10s %d%n", plan, count));

            System.out.println("\nВыручка по тарифам (groupingBy + summingDouble):");
            billing.revenueByPlan()
                    .forEach((plan, sum) -> System.out.printf("  %-10s %10.2f руб.%n", plan, sum));

            DoubleSummaryStatistics stats = billing.billingStatistics();
            System.out.printf("%nЧек: мин %.2f / средний %.2f / макс %.2f руб.%n",
                    stats.getMin(), stats.getAverage(), stats.getMax());

            double vipThreshold = 1200.0;
            List<Subscription> vipClients = billing.findVipClients(vipThreshold);
            System.out.printf("%nVIP-клиенты (чек дороже %.0f руб.): %d%n", vipThreshold, vipClients.size());
            billing.topClients(5).forEach(client -> System.out.println("  " + client));

            billing.findMostExpensive().ifPresent(subscription ->
                    System.out.printf("%nСамый дорогой клиент: %s — %.2f руб.%n",
                            subscription.getOwnerName(), subscription.calculateBillingPrice()));

            printHeader("ОПЛАТА И ОБРАБОТКА ИСКЛЮЧЕНИЙ");
            double paid = billing.pay(vip.getEmail());
            System.out.printf("Оплата прошла успешно: %.2f руб.%n", paid);

            // Демонстрация SubscriptionNotFoundException
            try {
                billing.pay("no-such-client@streambox.ru");
            } catch (SubscriptionNotFoundException e) {
                System.out.println("Перехвачено SubscriptionNotFoundException: " + e.getMessage());
            }

            // Демонстрация InvalidSubscriptionException
            try {
                billing.addSubscription(UserSubscription.builder()
                        .ownerName("Тест Отрицательный")
                        .email("negative@streambox.ru")
                        .planName("BASIC")
                        .baseMonthlyPrice(-100.0)
                        .build());
            } catch (InvalidSubscriptionException e) {
                System.out.println("Перехвачено InvalidSubscriptionException: " + e.getMessage());
            }

            printHeader("ГОТОВО");
            System.out.printf("Итого оплачено за сеанс: %.2f руб.%n", billing.getTotalPaid());

        } catch (InvalidSubscriptionException | SubscriptionNotFoundException e) {
            System.err.println("Критическая ошибка работы биллинга: " + e.getMessage());
        }
    }

    /** Печать заголовка раздела. */
    private static void printHeader(String title) {
        System.out.println();
        System.out.println("=".repeat(60));
        System.out.println("  " + title);
        System.out.println("=".repeat(60));
    }
}
