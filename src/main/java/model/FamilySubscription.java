package model;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

/**
 * Семейная подписка: к базовому тарифу добавляются дополнительные участники,
 * каждый из которых стоит 30% от базовой цены тарифа.
 */
@Getter
@Setter
@ToString(callSuper = true)
@SuperBuilder
public class FamilySubscription extends Subscription {

    /** Доля базовой цены за каждого дополнительного участника. */
    public static final double EXTRA_MEMBER_RATE = 0.30;

    /** Количество дополнительных участников (кроме владельца). */
    private int extraMembers;

    /**
     * Итог = базовый тариф + опции + доплата за участников,
     * затем скидка по промокоду.
     */
    @Override
    public double calculateBillingPrice() {
        double membersFee = getBaseMonthlyPrice() * EXTRA_MEMBER_RATE * extraMembers;
        double total = getBaseMonthlyPrice() + calculateOptionsPrice() + membersFee;
        return round(applyPromo(total));
    }
}
