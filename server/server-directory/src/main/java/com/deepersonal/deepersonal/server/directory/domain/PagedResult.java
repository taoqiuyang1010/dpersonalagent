package com.deepersonal.deepersonal.server.directory.domain;

import java.util.List;

/**
 * One page of directory rows.
 *
 * @param items rows on this page
 * @param total total matching rows
 * @param page zero-based page index
 * @param size page size
 * @param <T> row type
 */
public record PagedResult<T>(List<T> items, long total, int page, int size) {
}
