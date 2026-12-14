package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.repository.IRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

/**
 * Repositori generik dalam memori yang aman terhadap konkurensi untuk unit test.
 */
public abstract class InMemoryRepository<T> implements IRepository<T, Integer> {

    private final Map<Integer, T> store = new LinkedHashMap<>();
    private final AtomicInteger sequence = new AtomicInteger(0);

    protected abstract int getId(T entity);

    protected abstract void setId(T entity, int id);

    protected int nextId() {
        return sequence.incrementAndGet();
    }

    @Override
    public synchronized T save(T entity) {
        if (getId(entity) <= 0) {
            setId(entity, nextId());
        }
        store.put(getId(entity), entity);
        return entity;
    }

    @Override
    public synchronized Optional<T> findById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public synchronized List<T> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public synchronized List<T> findBy(Predicate<T> predicate) {
        return store.values().stream().filter(predicate).toList();
    }

    @Override
    public synchronized boolean deleteById(Integer id) {
        if (id == null) {
            return false;
        }
        return store.remove(id) != null;
    }
}
