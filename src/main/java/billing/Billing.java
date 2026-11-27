package billing;

import exceptions.InvalidSubscriptionException;
import exceptions.SubscriptionNotFoundException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import model.Subscription;
import service.Notification;

import java.util.DoubleSummaryStatistics;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Comparator;
import java.util.stream.Collectors;

/**
 * Управляющий класс биллинга: база подписок и аналитика.
 * <p>
 * ЭТАП 4. Все методы аналитики переписаны на Stream API и лямбда-выражения,
 * классические циклы {@code for}/{@code while} в них не используются;
 * применяются ссылки на методы ({@code Subscription::calculateBillingPrice}).
 * <p>
 * ЭТАП 2 (Lombok): {@code @RequiredArgsConstructor} генерирует конструктор
 * только для незаинициализированного final-поля {@code notification}
 * (поле {@code database} уже проинициализировано, поэтому в конструктор не попадает).
 */
@Slf4j
@Getter
@RequiredArgsConstructor
public class Billing {

    /** База подписок: ключ — e-mail клиента. */
    private final Map<String, Subscription> database = new HashMap<>();

    /** Сервис оповещения клиентов. */
    private final Notification notification;

    /** Накопленная сумма успешно проведённых оплат. */
    private double totalPaid;

    // ------------------------------------------------------------------
    // Работа с базой
    // ------------------------------------------------------------------

    /**
     * Регистрирует подписку в базе HashMap.
     *
     * @throws InvalidSubscriptionException если подписка не проходит валидацию
     *                                     (например, отрицательная цена)
     */
    public void addSubscription(Subscription subscription) throws InvalidSubscriptionException {
        if (subscription == null) {
            throw new InvalidSubscriptionException("Подписка не может быть null");
        }
        subscription.validate();
        database.put(subscription.getEmail(), subscription);
    }

    /**
     * Регистрирует сразу пачку подписок (например, 50 сгенерированных Datafaker).
     * <p>
     * Здесь оставлен обычный цикл, потому что метод не относится к аналитике:
     * {@code forEach} с лямбдой не может пробросить проверяемое (checked)
     * исключение {@link InvalidSubscriptionException}.
     */
    public void addAll(List<Subscription> subscriptions) throws InvalidSubscriptionException {
        for (Subscription subscription : subscriptions) {
            addSubscription(subscription);
        }
        log.info("В базу добавлено записей: {}, всего в базе: {}", subscriptions.size(), database.size());
    }

    /**
     * Проводит оплату подписки по e-mail.
     *
     * @return списанная сумма
     * @throws SubscriptionNotFoundException если подписки с таким e-mail нет в базе
     */
    public double pay(String email) throws SubscriptionNotFoundException {
        Subscription subscription = Optional.ofNullable(database.get(email))
                .orElseThrow(() -> new SubscriptionNotFoundException(
                        "Подписка с e-mail " + email + " не найдена"));

        double amount = subscription.calculateBillingPrice();
        totalPaid += amount;
        notification.notifyClient(subscription, "Списано " + amount + " руб. за тариф "
                + subscription.getPlanName());
        return amount;
    }

    /** Количество подписок в базе. */
    public int size() {
        return database.size();
    }

    // ------------------------------------------------------------------
    // ЭТАП 4. Аналитика: только Stream API, без циклов
    // ------------------------------------------------------------------

    /**
     * Фильтрация и поиск: VIP-клиенты, чей итоговый чек дороже заданной суммы.
     */
    public List<Subscription> findVipClients(double minTotal) {
        return database.values().stream()
                .filter(subscription -> subscription.calculateBillingPrice() > minTotal)
                .sorted(Comparator.comparingDouble(Subscription::calculateBillingPrice).reversed())
                .toList();
    }

    /**
     * Агрегация выручки по всей базе.
     */
    public double calculateTotalRevenue() {
        return database.values().stream()
                .mapToDouble(Subscription::calculateBillingPrice)
                .sum();
    }

    /**
     * Количество подписок конкретного тарифа (например, "PREMIUM").
     */
    public long countByPlan(String planName) {
        return database.values().stream()
                .filter(subscription -> planName.equalsIgnoreCase(subscription.getPlanName()))
                .count();
    }

    /**
     * Группировка клиентов по тарифам.
     */
    public Map<String, List<Subscription>> groupByPlan() {
        return database.values().stream()
                .collect(Collectors.groupingBy(Subscription::getPlanName));
    }

    /**
     * Количество подписок в разрезе тарифов (groupingBy + counting).
     */
    public Map<String, Long> countGroupedByPlan() {
        return database.values().stream()
                .collect(Collectors.groupingBy(Subscription::getPlanName, Collectors.counting()));
    }

    /**
     * Выручка в разрезе тарифов (groupingBy + summingDouble).
     */
    public Map<String, Double> revenueByPlan() {
        return database.values().stream()
                .collect(Collectors.groupingBy(
                        Subscription::getPlanName,
                        Collectors.summingDouble(Subscription::calculateBillingPrice)));
    }

    /**
     * Статистика по чекам: минимум, максимум, среднее, сумма.
     */
    public DoubleSummaryStatistics billingStatistics() {
        return database.values().stream()
                .mapToDouble(Subscription::calculateBillingPrice)
                .summaryStatistics();
    }

    /**
     * Самый дорогой клиент.
     */
    public Optional<Subscription> findMostExpensive() {
        return database.values().stream()
                .max(Comparator.comparingDouble(Subscription::calculateBillingPrice));
    }

    /**
     * Топ-N клиентов по сумме чека в виде строк "Имя (e-mail) — сумма".
     */
    public List<String> topClients(int limit) {
        return database.values().stream()
                .sorted(Comparator.comparingDouble(Subscription::calculateBillingPrice).reversed())
                .limit(limit)
                .map(subscription -> "%s (%s) — %.2f руб.".formatted(
                        subscription.getOwnerName(),
                        subscription.getEmail(),
                        subscription.calculateBillingPrice()))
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
                .filter(subscription -> subscription.getAppliedPromo() != null)
                .count();
        return withPromo * 100.0 / database.size();
    }
}
