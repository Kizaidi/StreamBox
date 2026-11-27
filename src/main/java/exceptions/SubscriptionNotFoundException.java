package exceptions;

import lombok.experimental.StandardException;

/**
 * Выбрасывается, когда подписка с указанным e-mail отсутствует в базе (HashMap).
 * Конструкторы генерирует Lombok ({@code @StandardException}).
 */
@StandardException
public class SubscriptionNotFoundException extends Exception {
}
