package com.projectlab.queue;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QueueService {

    private final QueueRepository queueRepository;

    public QueueService(QueueRepository queueRepository) {
        this.queueRepository = queueRepository;
    }

    @Transactional
    public QueueCustomer add(String name) {
        return queueRepository.add(name.trim());
    }

    @Transactional(readOnly = true)
    public List<QueueCustomer> listWaiting() {
        return queueRepository.findWaiting();
    }

    @Transactional(readOnly = true)
    public Optional<QueueCustomer> findById(long id) {
        return queueRepository.findById(id);
    }

    @Transactional
    public Optional<QueueCustomer> callNext() {
        queueRepository.completeCurrentCustomer();

        Optional<QueueCustomer> next = queueRepository.findNextWaiting();
        if (next.isEmpty()) {
            return Optional.empty();
        }

        long customerId = next.get().id();
        queueRepository.markServing(customerId);
        return queueRepository.findById(customerId);
    }

    @Transactional
    public boolean remove(long id) {
        return queueRepository.delete(id);
    }
}
