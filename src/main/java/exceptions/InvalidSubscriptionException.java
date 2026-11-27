package exceptions;

import lombok.experimental.StandardException;

/**
 * Выбрасывается при попытке создать/зарегистрировать некорректную подписку
 * (отрицательная цена, пустой e-mail, некорректный промокод).
 * <p>
 * ЭТАП 2 (Lombok): аннотация {@code @StandardException} генерирует на этапе
 * КОМПИЛЯЦИИ весь набор стандартных конструкторов исключения:
 * {@code ()}, {@code (String message)}, {@code (Throwable cause)},
 * {@code (String message, Throwable cause)} — вручную их писать не нужно.
 */
@StandardException
public class InvalidSubscriptionException extends Exception {
}
