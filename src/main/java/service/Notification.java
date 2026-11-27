package service;

import model.Rental;

/**
 * Сервис оповещения клиента (функциональный интерфейс:
 * в тестах вместо реализации можно подставить лямбда-выражение).
 */
public interface Notification {

    /**
     * Отправляет клиенту сообщение.
     *
     * @param rental  заявка на прокат
     * @param message текст сообщения
     */
    void notifyClient(Rental rental, String message);
}
