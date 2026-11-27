package model;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

/**
 * Персональная подписка одного пользователя.
 * <p>
 * Пример создания (ЭТАП 2, @SuperBuilder):
 * <pre>
 * UserSubscription sub = UserSubscription.builder()
 *         .ownerName("Иван Петров")
 *         .email("ivan@example.com")
 *         .planName("PREMIUM")
 *         .baseMonthlyPrice(899.0)
 *         .build();
 * </pre>
 */
@Getter
@Setter
@ToString(callSuper = true)
@SuperBuilder
public class UserSubscription extends Subscription {

    /** Скидка 10% при оплате сразу за год. */
    private static final double ANNUAL_DISCOUNT = 0.10;

    /** Оплата за год вместо месяца. */
    private boolean annualPayment;

    /**
     * Итог = базовый тариф + опции, затем скидка по промокоду,
     * затем скидка за годовую оплату.
     */
    @Override
    public double calculateBillingPrice() {
        double total = getBaseMonthlyPrice() + calculateOptionsPrice();
        total = applyPromo(total);
        if (annualPayment) {
            total = total * (1 - ANNUAL_DISCOUNT);
        }
        return round(total);
    }
}
