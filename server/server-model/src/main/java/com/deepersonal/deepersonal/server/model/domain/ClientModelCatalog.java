package com.deepersonal.deepersonal.server.model.domain;

import java.util.List;

/**
 * Versioned client model catalog.
 *
 * @param version stable digest of the visible catalog
 * @param models enabled models visible to the caller
 */
public record ClientModelCatalog(String version, List<ClientModel> models) {
}
