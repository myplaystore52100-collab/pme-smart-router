package com.pnc.pme.constant;

/**
 * Shared constants so we're not sprinkling string literals around the code.
 */
public final class Constants {

    private Constants() {
    }

    public static final String CONFIG_DOCUMENT_ID = "config";
    public static final String REFRESH_LOCK_ID = "refresh_lock";

    // Tracing: Router V2 sends this; we read it, log it, echo it back as traceId.
    public static final String TRACE_ID_HEADER = "X-Trace-Id";
    public static final String TRACE_ID_MDC_KEY = "traceId";

    public static final String FLAG_YES = "Y";
    public static final String FLAG_NO = "N";

    public static final String RULE_FILE_SUFFIX = "-rule.json";

    // statusCode values in the response envelope
    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_NO_ROUTE = "NO_ROUTE";
    public static final String STATUS_FAIL = "FAIL";

    public static final String REASON_ROUTED_PREFIX = "Payment routed via ";
    public static final String REASON_NO_ROUTE = "No eligible rail found for this payment";
}
