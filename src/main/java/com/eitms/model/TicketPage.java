package com.eitms.model;

import java.util.List;

public final class TicketPage<T> {
    private final List<T> items;
    private final int currentPage;
    private final int totalPages;
    private final long totalRecords;

    public TicketPage(List<T> items, int currentPage, int totalPages, long totalRecords) {
        this.items = List.copyOf(items);
        this.currentPage = currentPage;
        this.totalPages = totalPages;
        this.totalRecords = totalRecords;
    }

    public List<T> getItems() {
        return items;
    }

    public int getCurrentPage() {
        return currentPage;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public long getTotalRecords() {
        return totalRecords;
    }

    public boolean isHasPrevious() {
        return currentPage > 1;
    }

    public boolean isHasNext() {
        return currentPage < totalPages;
    }

    public int getPreviousPage() {
        return Math.max(1, currentPage - 1);
    }

    public int getNextPage() {
        return Math.min(totalPages, currentPage + 1);
    }
}
