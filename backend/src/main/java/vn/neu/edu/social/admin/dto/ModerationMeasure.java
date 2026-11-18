package vn.neu.edu.social.admin.dto;

/** SUSPEND_ACCOUNT locks the account for HandleReportRequest.suspendDays days, then it opens again by itself. */
public enum ModerationMeasure { HIDE_CONTENT, LOCK_GROUP, WARN_USER, SUSPEND_ACCOUNT, LOCK_ACCOUNT }
