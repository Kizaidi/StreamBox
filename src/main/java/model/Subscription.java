package model;

import exceptions.InvalidSubscriptionException;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Базовая (абстрактная) подписка StreamBox.
 * <p>
 * ЭТАП 2 (Lombok). Из класса удалены все рукописные геттеры, сеттеры и
 * конструкторы, вместо них:
 * <ul>
 *     <li>{@code @Getter} / {@code @Setter} — генерация аксессоров
 *         (для final-полей сеттеры не создаются);</li>
 *     <li>{@code @ToString} — читаемое представление объекта;</li>
 *     <li>{@code @SuperBuilder} — билдер, работающий с НАСЛЕДОВАНИЕМ:
 *         обычный {@code @Builder} не видит поля родителя, поэтому у подписок
 *         (родитель + 2 наследника) используется именно {@code @SuperBuilder}.</li>
 * </ul>
 * Важно: все аннотации Lombok работают на этапе КОМПИЛЯЦИИ
 * (annotation processing), в итоговом .class-файле это обычные методы,
 * поэтому Lombok подключён с областью видимости {@code provided}.
 */
@Getter
@Setter
@ToString
@SuperBuilder
public abstract class Subscription {

    /** Имя владельца подписки. */
    private final String ownerName;

    /** E-mail — он же ключ в базе HashMap. */
    private final String email;

    /** Название тарифа: BASIC / STANDARD / PREMIUM / FAMILY. */
    private final String planName;

    /** Базовая стоимость тарифа в месяц, руб. */
    private final double baseMonthlyPrice;

    /** Набор подключённых опций. */
    @Builder.Default
    private List<Option> options = new ArrayList<>();

    /** Применённый промокод (может отсутствовать). */
    private PromoCode appliedPromo;

    /**
     * Итоговая сумма к оплате за месяц. Считается по-разному для разных
     * видов подписок, поэтому метод абстрактный (полиморфизм).
     */
    public abstract double calculateBillingPrice();

    /**
     * Суммарная стоимость всех опций — Stream API вместо цикла for.
     */
    public double calculateOptionsPrice() {
        return getOptions().stream()
                .mapToDouble(Option::getMonthlyPrice)
                .sum();
    }

    /** Null-safe доступ к списку опций (Lombok не перезапишет уже существующий метод). */
    public List<Option> getOptions() {
        if (options == null) {
            options = new ArrayList<>();
        }
        return options;
    }

    /** Добавляет опцию к подписке. */
    public void addOption(Option option) {
        getOptions().add(option);
    }

    /**
     * Проверка бизнес-правил подписки.
     *
     * @throws InvalidSubscriptionException если данные подписки некорректны
     */
    public void validate() throws InvalidSubscriptionException {
        if (email == null || email.isBlank()) {
            throw new InvalidSubscriptionException("У подписки не указан e-mail");
        }
        if (baseMonthlyPrice < 0) {
            throw new InvalidSubscriptionException(
                    "Отрицательная стоимость подписки для " + email + ": " + baseMonthlyPrice);
        }
        boolean hasNegativeOption = getOptions().stream()
                .anyMatch(option -> option.getMonthlyPrice() < 0);
        if (hasNegativeOption) {
            throw new InvalidSubscriptionException("Отрицательная стоимость опции у подписки " + email);
        }
    }

    /** Применяет промокод, если он есть. */
    protected double applyPromo(double price) {
        return appliedPromo == null ? price : appliedPromo.applyTo(price);
    }

    /** Округление денежной суммы до копеек. */
    protected static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
