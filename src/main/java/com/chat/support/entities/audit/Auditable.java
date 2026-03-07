package com.chat.support.entities.audit;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.util.Date;

@Data
@MappedSuperclass

@EntityListeners(AuditingEntityListener.class)
public abstract class Auditable<U> implements Serializable {
    private static final long serialVersionUID = 1L;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSZ")
    @CreatedDate
    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "create_date_time")
    protected Date createDateTime;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSZ")
    @LastModifiedDate
    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "updated_date_time")
    protected Date updatedDateTime;


    @LastModifiedBy
    @Column(name = "updated_by")
    protected U updatedBy;

    @CreatedBy
    @Column(name = "create_by")
    protected U createdBy;

    @Column(name = "is_deleted")
    protected boolean isDeleted = false;
}
