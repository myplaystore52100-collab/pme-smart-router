package com.pnc.pme.model.enums;

/**
 * Supported comparison operators usable in rule conditions.
 * Each operator has a corresponding OperatorStrategy implementation.
 */
public enum Operator {
    EQUALS,
    NOT_EQUALS,
    GREATER_THAN,
    LESS_THAN,
    LESS_THAN_FIELD,
    BEFORE_TIME,
    AFTER_TIME,
    IS_WEEKDAY,
    IS_WEEKEND_OR_HOLIDAY,
    IN_TIME_WINDOW
}
