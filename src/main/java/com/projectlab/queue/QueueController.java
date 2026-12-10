package com.projectlab.queue;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/queue")
public class QueueController {

    private final QueueService queueService;

    public QueueController(QueueService queueService) {
        this.queueService = queueService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public QueueCustomer add(@Valid @RequestBody CreateCustomerRequest request) {
        return queueService.add(request.name());
    }

    @GetMapping
    public List<QueueCustomer> listWaiting() {
        return queueService.listWaiting();
    }

    @GetMapping("/{id}")
    public QueueCustomer get(@PathVariable @Positive long id) {
        return queueService.findById(id)
                .orElseThrow(() -> new CustomerNotFoundException(id));
    }

    @PostMapping("/next")
    public QueueCustomer callNext() {
        return queueService.callNext()
                .orElseThrow(QueueEmptyException::new);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable @Positive long id) {
        if (!queueService.remove(id)) {
            throw new CustomerNotFoundException(id);
        }
    }
}
