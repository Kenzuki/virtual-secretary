package com.worksphere.secretary.conversation.domain.model;

import com.worksphere.secretary.domain.core.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

@MappedSuperclass
abstract class JpaEntity<ID> extends Entity<ID> {

    @Id
    private ID id;

    protected JpaEntity() { super(); }

    protected JpaEntity(ID id) {
        super(id);
        this.id = id;
    }

    @Override
    public ID getId() { return id; }
}
