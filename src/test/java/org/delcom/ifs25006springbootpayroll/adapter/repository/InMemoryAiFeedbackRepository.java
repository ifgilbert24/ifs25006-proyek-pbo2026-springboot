package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.model.AiFeedback;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAiFeedbackRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Repositori in-memory untuk pengujian fitur umpan balik AI.
 */
public class InMemoryAiFeedbackRepository implements IAiFeedbackRepository {

    private final List<AiFeedback> items = Collections.synchronizedList(new ArrayList<>());
    private final AtomicInteger seq = new AtomicInteger(1);

    @Override
    public AiFeedback save(AiFeedback feedback) {
        AiFeedback saved = new AiFeedback(
                seq.getAndIncrement(),
                feedback.userId(),
                feedback.featureCode(),
                feedback.helpful(),
                feedback.reason(),
                feedback.createdAt()
        );
        items.add(saved);
        return saved;
    }

    @Override
    public List<AiFeedback> findRecent(int limit) {
        synchronized (items) {
            List<AiFeedback> copy = new ArrayList<>(items);
            Collections.reverse(copy);
            return copy.stream().limit(Math.max(1, limit)).toList();
        }
    }

    @Override
    public long countHelpful(boolean helpful) {
        synchronized (items) {
            return items.stream().filter(f -> f.helpful() == helpful).count();
        }
    }
}
