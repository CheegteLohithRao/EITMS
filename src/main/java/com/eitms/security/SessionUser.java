package com.eitms.security;

import java.io.Serial;
import java.io.Serializable;

public final class SessionUser implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final long userId;
    private final Long homeDepartmentId;
    private final String fullName;
    private final String email;
    private final String homeDepartmentName;

    public SessionUser(long userId, Long homeDepartmentId, String fullName, String email,
                       String homeDepartmentName) {
        this.userId = userId;
        this.homeDepartmentId = homeDepartmentId;
        this.fullName = fullName;
        this.email = email;
        this.homeDepartmentName = homeDepartmentName;
    }

    public long getUserId() {
        return userId;
    }

    public Long getHomeDepartmentId() {
        return homeDepartmentId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getHomeDepartmentName() {
        return homeDepartmentName;
    }
}
