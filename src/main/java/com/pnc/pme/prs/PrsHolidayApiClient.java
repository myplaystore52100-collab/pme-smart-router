package com.pnc.pme.prs;

import java.util.List;

/**
 * Reads the holiday list from the PRS common-services holiday API.
 */
public interface PrsHolidayApiClient {

    List<HolidayBean> fetchAll();
}
