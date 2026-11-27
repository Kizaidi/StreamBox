package model;

import exceptions.InvalidSubscriptionException;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.ToString;

/**
 * Промокод со скидкой в процентах (восстановленный класс из ЛР №3).
 * <p>
 * Конструктор сгенерирован Lombok, но закрыт ({@code AccessLevel.PRIVATE}),
 * а объект создаётся через фабричный метод {@link #of(String, int)} —
 * так валидация скидки не может быть пропущена.
 */
@Getter
@ToString
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class PromoCode {

    /** Код, который вводит клиент. */
    private final String code;

    /** Размер скидки в процентах (0..100). */
    private final int discountPercent;

    /**
     * Фабричный метод с проверкой корректности скидки.
     *
     * @throws InvalidSubscriptionException если скидка вне диапазона 0..100 или код пустой
     */
    public static PromoCode of(String code, int discountPercent) throws InvalidSubscriptionException {
        if (code == null || code.isBlank()) {
            throw new InvalidSubscriptionException("Промокод не может быть пустым");
        }
        if (discountPercent < 0 || discountPercent > 100) {
            throw new InvalidSubscriptionException(
                    "Некорректная скидка по промокоду " + code + ": " + discountPercent + "%");
        }
        return new PromoCode(code.toUpperCase(), discountPercent);
    }

    /**
     * Применяет скидку к сумме.
     *
     * @param price сумма до скидки
     * @return сумма после скидки
     */
    public double applyTo(double price) {
        return price - price * discountPercent / 100.0;
    }
}
