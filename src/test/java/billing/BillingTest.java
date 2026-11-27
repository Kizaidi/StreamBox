package billing;

import exceptions.InvalidSubscriptionException;
import exceptions.SubscriptionNotFoundException;
import model.FamilySubscription;
import model.Option;
import model.PromoCode;
import model.Subscription;
import model.UserSubscription;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import service.Notification;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ЭТАП 5. Модульные тесты биллинга (JUnit 5).
 * Каждый тест построен по промышленному стандарту AAA:
 * Arrange (подготовка) — Act (действие) — Assert (проверка).
 */
class BillingTest {

    /** Точность сравнения денежных сумм. */
    private static final double DELTA = 0.001;

    /** Счётчик отправленных оповещений (вместо реального e-mail — заглушка-лямбда). */
    private AtomicInteger sentNotifications;

    private Billing billing;

    @BeforeEach
    void setUp() {
        sentNotifications = new AtomicInteger();
        Notification stub = (subscription, message) -> sentNotifications.incrementAndGet();
        billing = new Billing(stub);
    }

    @Test
    @DisplayName("1. Расчёт стоимости: тариф + опции + скидка по промокоду")
    void shouldCalculatePriceWithOptionsAndPromoCode() throws InvalidSubscriptionException {
        // Arrange: PREMIUM 899 + опции (199 + 299) = 1397, промокод -15%
        UserSubscription subscription = UserSubscription.builder()
                .ownerName("Иван Петров")
                .email("ivan@example.com")
                .planName("PREMIUM")
                .baseMonthlyPrice(899.0)
                .appliedPromo(PromoCode.of("STUDENT", 15))
                .build();
        subscription.addOption(new Option("4K", 199.0));
        subscription.addOption(new Option("Спорт", 299.0));

        // Act
        double price = subscription.calculateBillingPrice();

        // Assert: 1397 * 0.85 = 1187.45
        assertEquals(1187.45, price, DELTA);
    }

    @Test
    @DisplayName("2. Исключение: подписка с отрицательной ценой не регистрируется")
    void shouldThrowInvalidSubscriptionExceptionOnNegativePrice() {
        // Arrange
        UserSubscription invalid = UserSubscription.builder()
                .ownerName("Отрицательный Тест")
                .email("negative@example.com")
                .planName("BASIC")
                .baseMonthlyPrice(-100.0)
                .build();

        // Act + Assert
        InvalidSubscriptionException exception = assertThrows(
                InvalidSubscriptionException.class,
                () -> billing.addSubscription(invalid));
        assertTrue(exception.getMessage().contains("negative@example.com"));
        assertEquals(0, billing.size());
    }

    @Test
    @DisplayName("3. Исключение: оплата несуществующего e-mail")
    void shouldThrowSubscriptionNotFoundExceptionOnUnknownEmail() {
        // Arrange — база пустая

        // Act + Assert
        assertThrows(SubscriptionNotFoundException.class,
                () -> billing.pay("unknown@example.com"));
    }

    @Test
    @DisplayName("4. Stream API: findVipClients возвращает только чеки дороже порога")
    void shouldFindOnlyVipClientsAboveThreshold() throws InvalidSubscriptionException {
        // Arrange: чеки 299, 748 и 1397 руб.
        fillThreeClients();

        // Act
        List<Subscription> vipClients = billing.findVipClients(700.0);

        // Assert
        assertEquals(2, vipClients.size());
        assertTrue(vipClients.stream().allMatch(s -> s.calculateBillingPrice() > 700.0));
        assertFalse(vipClients.stream().anyMatch(s -> s.getEmail().equals("cheap@example.com")));
        // отсортировано по убыванию суммы
        assertEquals("premium@example.com", vipClients.get(0).getEmail());
    }

    @Test
    @DisplayName("5. Stream API: агрегация общей выручки по базе")
    void shouldCalculateTotalRevenue() throws InvalidSubscriptionException {
        // Arrange: 299 + 748 + 1397
        fillThreeClients();

        // Act
        double revenue = billing.calculateTotalRevenue();

        // Assert
        assertEquals(2444.0, revenue, DELTA);
    }

    @Test
    @DisplayName("6. Stream API: подсчёт и группировка по тарифам")
    void shouldCountAndGroupSubscriptionsByPlan() throws InvalidSubscriptionException {
        // Arrange
        fillThreeClients();

        // Act
        long premiumCount = billing.countByPlan("PREMIUM");
        Map<String, List<Subscription>> grouped = billing.groupByPlan();

        // Assert
        assertEquals(1, premiumCount);
        assertEquals(3, grouped.size());
        assertEquals(1, grouped.get("STANDARD").size());
        assertEquals(0, billing.countByPlan("FAMILY"));
    }

    @Test
    @DisplayName("7. (свой тест) Семейный тариф: доплата 30% за каждого участника")
    void shouldAddFeeForEachFamilyMember() {
        // Arrange: база 700 руб. + 2 дополнительных участника по 30%
        FamilySubscription family = FamilySubscription.builder()
                .ownerName("Семья Ивановых")
                .email("family@example.com")
                .planName("FAMILY")
                .baseMonthlyPrice(700.0)
                .extraMembers(2)
                .build();

        // Act
        double price = family.calculateBillingPrice();

        // Assert: 700 + 700 * 0.3 * 2 = 1120
        assertEquals(1120.0, price, DELTA);
    }

    @Test
    @DisplayName("8. (свой тест) Успешная оплата: сумма накапливается и уходит оповещение")
    void shouldAccumulatePaymentsAndNotifyClient() throws Exception {
        // Arrange
        fillThreeClients();

        // Act
        double paid = billing.pay("premium@example.com");

        // Assert
        assertEquals(1397.0, paid, DELTA);
        assertEquals(1397.0, billing.getTotalPaid(), DELTA);
        assertEquals(1, sentNotifications.get());
    }

    @Test
    @DisplayName("9. (свой тест) Некорректный промокод не создаётся")
    void shouldRejectPromoCodeWithWrongDiscount() {
        // Arrange + Act + Assert
        assertThrows(InvalidSubscriptionException.class, () -> PromoCode.of("HACK", 150));
        assertThrows(InvalidSubscriptionException.class, () -> PromoCode.of("  ", 10));
    }

    @Test
    @DisplayName("10. (свой тест) Годовая оплата даёт скидку 10%")
    void shouldApplyAnnualDiscount() {
        // Arrange
        UserSubscription annual = UserSubscription.builder()
                .ownerName("Годовой Клиент")
                .email("annual@example.com")
                .planName("STANDARD")
                .baseMonthlyPrice(1000.0)
                .annualPayment(true)
                .build();

        // Act
        double price = annual.calculateBillingPrice();

        // Assert
        assertEquals(900.0, price, DELTA);
    }

    /**
     * Общая подготовка данных: три клиента с чеками 299, 748 и 1397 руб.
     */
    private void fillThreeClients() throws InvalidSubscriptionException {
        UserSubscription cheap = UserSubscription.builder()
                .ownerName("Пётр Базовый")
                .email("cheap@example.com")
                .planName("BASIC")
                .baseMonthlyPrice(299.0)
                .build();

        UserSubscription middle = UserSubscription.builder()
                .ownerName("Анна Стандартная")
                .email("middle@example.com")
                .planName("STANDARD")
                .baseMonthlyPrice(549.0)
                .build();
        middle.addOption(new Option("4K", 199.0));

        UserSubscription premium = UserSubscription.builder()
                .ownerName("Сергей Премиальный")
                .email("premium@example.com")
                .planName("PREMIUM")
                .baseMonthlyPrice(899.0)
                .build();
        premium.addOption(new Option("4K", 199.0));
        premium.addOption(new Option("Спорт", 299.0));

        billing.addAll(List.of(cheap, middle, premium));
    }
}
