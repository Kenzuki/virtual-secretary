package com.worksphere.secretary.conversation.domain.model;

import com.worksphere.secretary.domain.core.AggregateRoot;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

@MappedSuperclass
abstract class JpaAggregateRoot<ID> extends AggregateRoot<ID> {

    @Id
    private ID id;

    protected JpaAggregateRoot() { super(); }

    protected JpaAggregateRoot(ID id) {
        super(id);
        this.id = id;
    }

    @Override
    public ID getId() { return id; }
}
