package com.pnc.pme.prs;

import java.util.List;

/**
 * Reads ABA records from the PRS ABA HTTP API (paged) during a refresh.
 */
public interface PrsAbaApiClient {

    List<Aba> fetchAll();
}
