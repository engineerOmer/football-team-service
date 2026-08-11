package com.omerfarukteam.footballteamservice.logging;

import org.slf4j.MDC;

import java.util.Map;

public final class LogFields {

    public static final String COMPONENT = "component";

    public static final String EVENT_TYPE = "eventType";

    public static final String AGGREGATE_ID = "aggregateId";

    public static final String QUEUE = "queue";

    public static final String ERROR_TYPE = "errorType";

    public static final String ERROR_KIND = "errorKind";

    public static final String HTTP_STATUS = "httpStatus";

    public static final String OPERATION = "operation";

    public static final String OUTCOME = "outcome";

    public static final String HTTP = "http";
    public static final String KAFKA = "kafka";
    public static final String RABBIT = "rabbit";
    public static final String OUTBOX = "outbox";
    public static final String SEARCH = "search";

    public static final String CLIENT = "client";
    public static final String SERVER = "server";

    public static final String DEAD_LETTERED = "dead-lettered";

    private LogFields() {
    }

    public static void with(Map<String, String> fields, Runnable action) {
        fields.forEach((key, value) -> {
            if (value != null) {
                MDC.put(key, value);
            }
        });
        try {
            action.run();
        } finally {
            fields.keySet().forEach(MDC::remove);
        }
    }
}
