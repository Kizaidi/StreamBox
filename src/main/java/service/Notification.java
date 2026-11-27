package service;

import model.Subscription;

/**
 * Сервис оповещения клиента (интерфейс из ЛР №3).
 */
public interface Notification {

    /**
     * Отправляет клиенту сообщение.
     *
     * @param subscription подписка клиента
     * @param message      текст сообщения
     */
    void notifyClient(Subscription subscription, String message);
}
