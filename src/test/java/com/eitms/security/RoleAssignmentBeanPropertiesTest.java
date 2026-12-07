package com.eitms.security;

import org.junit.jupiter.api.Test;

import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertTrue;

class RoleAssignmentBeanPropertiesTest {
    @Test
    void exposesRolePropertiesToJspExpressionLanguage() throws Exception {
        Set<String> properties = Arrays.stream(
                        Introspector.getBeanInfo(RoleAssignment.class).getPropertyDescriptors())
                .map(PropertyDescriptor::getName)
                .collect(Collectors.toSet());

        assertTrue(properties.containsAll(Set.of("roleCode", "scopeType", "departmentId")));
    }
}
