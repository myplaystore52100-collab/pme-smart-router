package com.pnc.pme.prs;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.List;

/**
 * The PRS holiday API response. The records are under listBeans; we ignore the paginator
 * since the whole set (a few years of holidays) comes back well within one page.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class HolidayResponse {
    private String status;
    private List<HolidayBean> listBeans;
}
