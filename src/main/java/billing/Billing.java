package billing;

import exceptions.InvalidSubscriptionException;
import exceptions.SubscriptionNotFoundException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import model.Rental;
import service.Notification;

import java.util.Comparator;
import java.util.DoubleSummaryStatistics;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Управляющий класс пункта проката: база заявок и аналитика
 * (вариант № 6 «Прокат лодок и каяков»).
 * <p>
 * ЭТАП 4. Все методы аналитики переписаны на Stream API и лямбда-выражения,
 * классические циклы {@code for} и {@code while} в них не используются;
 * применяются ссылки на методы ({@code Rental::calculateBillingPrice}).
 * <p>
 * ЭТАП 2 (Lombok): {@code @RequiredArgsConstructor} генерирует конструктор
 * только для незаинициализированного final-поля {@code notification}
 * (поле {@code database} уже проинициализировано и в конструктор не попадает).
 */
@Slf4j
@Getter
@RequiredArgsConstructor
public class Billing {

    /** База заявок на прокат: ключ — e-mail клиента. */
    private final Map<String, Rental> database = new HashMap<>();

    /** Сервис оповещения клиентов. */
    private final Notification notification;

    /** Накопленная сумма успешно проведённых оплат. */
    private double totalPaid;

    // ------------------------------------------------------------------
    // Работа с базой
    // ------------------------------------------------------------------

    /**
     * Регистрирует заявку на прокат в базе HashMap.
     *
     * @throws InvalidSubscriptionException если заявка не проходит валидацию
     *                                      (например, отрицательная цена)
     */
    public void addRental(Rental rental) throws InvalidSubscriptionException {
        if (rental == null) {
            throw new InvalidSubscriptionException("Заявка на прокат не может быть null");
        }
        rental.validate();
        database.put(rental.getEmail(), rental);
    }

    /**
     * Регистрирует сразу пачку заявок (например, 50 сгенерированных Datafaker).
     * <p>
     * Здесь оставлен обычный цикл, потому что метод не относится к аналитике:
     * {@code forEach} с лямбдой не может пробросить проверяемое (checked)
     * исключение {@link InvalidSubscriptionException}.
     */
    public void addAll(List<Rental> rentals) throws InvalidSubscriptionException {
        for (Rental rental : rentals) {
            addRental(rental);
        }
        log.info("В базу добавлено заявок: {}, всего в базе: {}", rentals.size(), database.size());
    }

    /**
     * Проводит оплату проката по e-mail.
     *
     * @return списанная сумма
     * @throws SubscriptionNotFoundException если заявки с таким e-mail нет в базе
     */
    public double pay(String email) throws SubscriptionNotFoundException {
        Rental rental = Optional.ofNullable(database.get(email))
                .orElseThrow(() -> new SubscriptionNotFoundException(
                        "Заявка на прокат с e-mail " + email + " не найдена"));

        double amount = rental.calculateBillingPrice();
        totalPaid += amount;
        notification.notifyClient(rental, "Списано " + amount + " руб. за прокат");
        return amount;
    }

    /** Количество заявок в базе. */
    public int size() {
        return database.size();
    }

    // ------------------------------------------------------------------
    // ЭТАП 4. Аналитика: только Stream API, без циклов
    // ------------------------------------------------------------------

    /**
     * Фильтрация и поиск: VIP-клиенты, чей чек дороже заданной суммы.
     */
    public List<Rental> findVipClients(double minTotal) {
        return database.values().stream()
                .filter(rental -> rental.calculateBillingPrice() > minTotal)
                .sorted(Comparator.comparingDouble(Rental::calculateBillingPrice).reversed())
                .toList();
    }

    /**
     * Агрегация выручки по всей базе.
     */
    public double calculateTotalRevenue() {
        return database.values().stream()
                .mapToDouble(Rental::calculateBillingPrice)
                .sum();
    }

    /**
     * Количество заявок на конкретный тип судна (например, "KAYAK").
     */
    public long countByBoatType(String boatType) {
        return database.values().stream()
                .filter(rental -> boatType.equalsIgnoreCase(rental.getBoatType()))
                .count();
    }

    /**
     * Группировка клиентов по типам судов.
     */
    public Map<String, List<Rental>> groupByBoatType() {
        return database.values().stream()
                .collect(Collectors.groupingBy(Rental::getBoatType));
    }

    /**
     * Количество заявок в разрезе типов судов (groupingBy + counting).
     */
    public Map<String, Long> countGroupedByBoatType() {
        return database.values().stream()
                .collect(Collectors.groupingBy(Rental::getBoatType, Collectors.counting()));
    }

    /**
     * Выручка в разрезе типов судов (groupingBy + summingDouble).
     */
    public Map<String, Double> revenueByBoatType() {
        return database.values().stream()
                .collect(Collectors.groupingBy(
                        Rental::getBoatType,
                        Collectors.summingDouble(Rental::calculateBillingPrice)));
    }

    /**
     * Суммарное число часов проката по всей базе.
     */
    public int totalRentedHours() {
        return database.values().stream()
                .mapToInt(Rental::getHours)
                .sum();
    }

    /**
     * Статистика по чекам: минимум, максимум, среднее, сумма.
     */
    public DoubleSummaryStatistics billingStatistics() {
        return database.values().stream()
                .mapToDouble(Rental::calculateBillingPrice)
                .summaryStatistics();
    }

    /**
     * Самый дорогой прокат.
     */
    public Optional<Rental> findMostExpensive() {
        return database.values().stream()
                .max(Comparator.comparingDouble(Rental::calculateBillingPrice));
    }

    /**
     * Топ-N клиентов по сумме чека в виде строк «Имя (e-mail) — сумма».
     */
    public List<String> topClients(int limit) {
        return database.values().stream()
                .sorted(Comparator.comparingDouble(Rental::calculateBillingPrice).reversed())
                .limit(limit)
                .map(rental -> "%s (%s, %s) — %.2f руб.".formatted(
                        rental.getClientName(),
                        rental.getEmail(),
                        rental.getBoatType(),
                        rental.calculateBillingPrice()))
                .toList();
    }

    /**
     * Доля клиентов, активировавших промокод, в процентах.
     */
    public double promoUsagePercent() {
        if (database.isEmpty()) {
            return 0.0;
        }
        long withPromo = database.values().stream()
                .filter(rental -> rental.getAppliedPromo() != null)
                .count();
        return withPromo * 100.0 / database.size();
    }
}
