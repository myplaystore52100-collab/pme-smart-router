package com.pnc.pme.prs;

import java.util.List;

/**
 * Reads customer profiles from the PRS Oracle view during a refresh.
 */
public interface PrsCustomerProfileClient {

    List<PrsCustomerProfileDto> fetchAll();
}
