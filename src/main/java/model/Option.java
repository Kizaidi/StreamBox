package model;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

/**
 * Дополнительная опция подписки (4K, Мультирум, Спорт и т.д.).
 * <p>
 * ЭТАП 2 (Lombok): геттеры, конструктор и toString() не написаны вручную —
 * их генерирует Lombok. Класс простой (2 поля), поэтому @Builder здесь не нужен:
 * {@code new Option("4K", 199.0)} читается не хуже билдера.
 */
@Getter
@ToString
@EqualsAndHashCode
@AllArgsConstructor
public class Option {

    /** Название опции. */
    private final String name;

    /** Стоимость опции в месяц, руб. */
    private final double monthlyPrice;
}
