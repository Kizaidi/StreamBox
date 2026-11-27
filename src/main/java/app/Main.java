package app;

import billing.Billing;
import exceptions.InvalidSubscriptionException;
import exceptions.SubscriptionNotFoundException;
import model.Equipment;
import model.IndividualRental;
import model.PromoCode;
import model.Rental;
import service.EmailNotification;
import service.RentalGenerator;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.DoubleSummaryStatistics;
import java.util.List;

/**
 * Точка входа приложения «Прокат лодок и каяков» (вариант № 6).
 * <p>
 * Демонстрирует: генерацию 50 клиентов через Datafaker (ЭТАП 3),
 * аналитику на Stream API (ЭТАП 4), объект, собранный билдером Lombok (ЭТАП 2),
 * и обработку исключений.
 */
public class Main {

    /** Сколько заявок генерировать (по заданию — не менее 50). */
    private static final int CLIENTS_TO_GENERATE = 50;

    public static void main(String[] args) {
        // Чтобы русский текст корректно печатался при запуске java -jar из терминала.
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));

        Billing billing = new Billing(new EmailNotification());

        try {
            // ЭТАП 3: наполняем базу HashMap 50 сгенерированными заявками
            RentalGenerator generator = new RentalGenerator();
            List<Rental> generated = generator.generate(CLIENTS_TO_GENERATE);
            billing.addAll(generated);

            // ЭТАП 2: объект, собранный билдером Lombok по шагам
            IndividualRental vip = IndividualRental.builder()
                    .clientName("Иван Петров")
                    .email("ivan.petrov@streambox.ru")
                    .boatType("MOTORBOAT")
                    .hourlyRate(1500.0)
                    .hours(4)
                    .appliedPromo(PromoCode.of("STUDENT", 15))
                    .build();
            vip.addEquipment(new Equipment("Спасательный жилет", 100.0));
            vip.addEquipment(new Equipment("GPS-трекер", 250.0));
            billing.addRental(vip);

            printHeader("БАЗА КЛИЕНТОВ ПУНКТА ПРОКАТА");
            System.out.printf("Всего заявок в HashMap: %d%n", billing.size());
            System.out.printf("Суммарно часов проката: %d%n", billing.totalRentedHours());
            System.out.println("Пример записи (Lombok @ToString):");
            System.out.println("  " + vip);

            printHeader("ЭТАП 4. АНАЛИТИКА ЧЕРЕЗ STREAM API");

            double revenue = billing.calculateTotalRevenue();
            System.out.printf("Общая выручка проката: %.2f руб.%n", revenue);

            long kayaks = billing.countByBoatType("KAYAK");
            System.out.printf("Заявок на каяки: %d%n", kayaks);

            System.out.printf("Клиентов с промокодом: %.1f%%%n", billing.promoUsagePercent());

            System.out.println("\nКоличество заявок по типам судов (groupingBy + counting):");
            billing.countGroupedByBoatType()
                    .forEach((type, count) -> System.out.printf("  %-12s %d%n", type, count));

            System.out.println("\nВыручка по типам судов (groupingBy + summingDouble):");
            billing.revenueByBoatType()
                    .forEach((type, sum) -> System.out.printf("  %-12s %10.2f руб.%n", type, sum));

            DoubleSummaryStatistics stats = billing.billingStatistics();
            System.out.printf("%nЧек: мин %.2f / средний %.2f / макс %.2f руб.%n",
                    stats.getMin(), stats.getAverage(), stats.getMax());

            double vipThreshold = 3000.0;
            List<Rental> vipClients = billing.findVipClients(vipThreshold);
            System.out.printf("%nVIP-клиенты (чек дороже %.0f руб.): %d%n", vipThreshold, vipClients.size());
            billing.topClients(5).forEach(client -> System.out.println("  " + client));

            billing.findMostExpensive().ifPresent(rental ->
                    System.out.printf("%nСамый дорогой прокат: %s — %.2f руб.%n",
                            rental.getClientName(), rental.calculateBillingPrice()));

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
                billing.addRental(IndividualRental.builder()
                        .clientName("Тест Отрицательный")
                        .email("negative@streambox.ru")
                        .boatType("KAYAK")
                        .hourlyRate(-100.0)
                        .hours(2)
                        .build());
            } catch (InvalidSubscriptionException e) {
                System.out.println("Перехвачено InvalidSubscriptionException: " + e.getMessage());
            }

            printHeader("ГОТОВО");
            System.out.printf("Итого оплачено за сеанс: %.2f руб.%n", billing.getTotalPaid());

        } catch (InvalidSubscriptionException | SubscriptionNotFoundException e) {
            System.err.println("Критическая ошибка работы пункта проката: " + e.getMessage());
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
