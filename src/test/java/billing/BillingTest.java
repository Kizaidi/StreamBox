package billing;

import exceptions.InvalidSubscriptionException;
import exceptions.SubscriptionNotFoundException;
import model.Equipment;
import model.GroupRental;
import model.IndividualRental;
import model.PromoCode;
import model.Rental;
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
 * ЭТАП 5. Модульные тесты пункта проката (JUnit 5).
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
        Notification stub = (rental, message) -> sentNotifications.incrementAndGet();
        billing = new Billing(stub);
    }

    @Test
    @DisplayName("1. Расчёт стоимости: часы проката + снаряжение + скидка по промокоду")
    void shouldCalculatePriceWithEquipmentAndPromoCode() throws InvalidSubscriptionException {
        // Arrange: каяк 400 руб/ч × 3 ч = 1200, снаряжение 100 + 150 = 250, промокод −15 %
        IndividualRental rental = IndividualRental.builder()
                .clientName("Иван Петров")
                .email("ivan@example.com")
                .boatType("KAYAK")
                .hourlyRate(400.0)
                .hours(3)
                .appliedPromo(PromoCode.of("STUDENT", 15))
                .build();
        rental.addEquipment(new Equipment("Спасательный жилет", 100.0));
        rental.addEquipment(new Equipment("Гермомешок", 150.0));

        // Act
        double price = rental.calculateBillingPrice();

        // Assert: 1450 × 0,85 = 1232.5
        assertEquals(1232.5, price, DELTA);
    }

    @Test
    @DisplayName("2. Исключение: заявка с отрицательной ценой не регистрируется")
    void shouldThrowInvalidSubscriptionExceptionOnNegativePrice() {
        // Arrange
        IndividualRental invalid = IndividualRental.builder()
                .clientName("Отрицательный Тест")
                .email("negative@example.com")
                .boatType("KAYAK")
                .hourlyRate(-100.0)
                .hours(2)
                .build();

        // Act + Assert
        InvalidSubscriptionException exception = assertThrows(
                InvalidSubscriptionException.class,
                () -> billing.addRental(invalid));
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
        // Arrange: чеки 700, 1400 и 3250 руб.
        fillThreeClients();

        // Act
        List<Rental> vipClients = billing.findVipClients(1000.0);

        // Assert
        assertEquals(2, vipClients.size());
        assertTrue(vipClients.stream().allMatch(r -> r.calculateBillingPrice() > 1000.0));
        assertFalse(vipClients.stream().anyMatch(r -> r.getEmail().equals("sup@example.com")));
        // отсортировано по убыванию суммы
        assertEquals("motorboat@example.com", vipClients.get(0).getEmail());
    }

    @Test
    @DisplayName("5. Stream API: агрегация общей выручки проката")
    void shouldCalculateTotalRevenue() throws InvalidSubscriptionException {
        // Arrange: 700 + 1400 + 3250
        fillThreeClients();

        // Act
        double revenue = billing.calculateTotalRevenue();

        // Assert
        assertEquals(5350.0, revenue, DELTA);
    }

    @Test
    @DisplayName("6. Stream API: подсчёт и группировка по типам судов")
    void shouldCountAndGroupRentalsByBoatType() throws InvalidSubscriptionException {
        // Arrange
        fillThreeClients();

        // Act
        long motorboats = billing.countByBoatType("MOTORBOAT");
        Map<String, List<Rental>> grouped = billing.groupByBoatType();

        // Assert
        assertEquals(1, motorboats);
        assertEquals(3, grouped.size());
        assertEquals(1, grouped.get("KAYAK").size());
        assertEquals(0, billing.countByBoatType("CANOE"));
    }

    @Test
    @DisplayName("7. (свой тест) Групповой прокат: каждое доп. судно стоит 80 %")
    void shouldChargeEightyPercentForEachExtraBoat() {
        // Arrange: каноэ 550 руб/ч × 4 ч = 2200, плюс 2 дополнительных судна
        GroupRental group = GroupRental.builder()
                .clientName("Группа туристов")
                .email("group@example.com")
                .boatType("CANOE")
                .hourlyRate(550.0)
                .hours(4)
                .extraBoats(2)
                .build();

        // Act
        double price = group.calculateBillingPrice();

        // Assert: 2200 × (1 + 0,8 × 2) = 5720
        assertEquals(5720.0, price, DELTA);
    }

    @Test
    @DisplayName("8. (свой тест) Успешная оплата: сумма накапливается и уходит оповещение")
    void shouldAccumulatePaymentsAndNotifyClient() throws Exception {
        // Arrange
        fillThreeClients();

        // Act
        double paid = billing.pay("motorboat@example.com");

        // Assert
        assertEquals(3250.0, paid, DELTA);
        assertEquals(3250.0, billing.getTotalPaid(), DELTA);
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
    @DisplayName("10. (свой тест) Прокат на целый день даёт скидку 10 %")
    void shouldApplyFullDayDiscount() {
        // Arrange: каяк 400 руб/ч × 8 ч = 3200
        IndividualRental fullDay = IndividualRental.builder()
                .clientName("Дневной Клиент")
                .email("fullday@example.com")
                .boatType("KAYAK")
                .hourlyRate(400.0)
                .hours(8)
                .fullDay(true)
                .build();

        // Act
        double price = fullDay.calculateBillingPrice();

        // Assert: 3200 × 0,9 = 2880
        assertEquals(2880.0, price, DELTA);
    }

    /**
     * Общая подготовка данных: три клиента с чеками 700, 1400 и 3250 руб.
     */
    private void fillThreeClients() throws InvalidSubscriptionException {
        IndividualRental sup = IndividualRental.builder()
                .clientName("Пётр Сапбордист")
                .email("sup@example.com")
                .boatType("SUP")
                .hourlyRate(350.0)
                .hours(2)
                .build();

        IndividualRental kayak = IndividualRental.builder()
                .clientName("Анна Каякер")
                .email("kayak@example.com")
                .boatType("KAYAK")
                .hourlyRate(400.0)
                .hours(3)
                .build();
        kayak.addEquipment(new Equipment("Запасное весло", 200.0));

        IndividualRental motorboat = IndividualRental.builder()
                .clientName("Сергей Капитан")
                .email("motorboat@example.com")
                .boatType("MOTORBOAT")
                .hourlyRate(1500.0)
                .hours(2)
                .build();
        motorboat.addEquipment(new Equipment("GPS-трекер", 250.0));

        billing.addAll(List.of(sup, kayak, motorboat));
    }
}
