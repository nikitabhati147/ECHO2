package com.echo.authority;

/** The escalation ladder, in order. */
public enum AuthorityLevel {
    /** The party directly responsible, e.g. the factory owner. */
    DIRECT,
    /** Local government body. */
    GOVERNMENT,
    /** NGOs: the last level. */
    NGO
}
