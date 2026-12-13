package com.classvoice.demo;

/** The "create a demo session" form. Field names are the ones the front-end page uses. */
public class DemoCreateForm {

    private String demoSubject;
    private String demoSection;
    private String sessionTitle;
    private String sessionDuration = "10";

    public String getDemoSubject() {
        return demoSubject;
    }

    public void setDemoSubject(String demoSubject) {
        this.demoSubject = demoSubject;
    }

    public String getDemoSection() {
        return demoSection;
    }

    public void setDemoSection(String demoSection) {
        this.demoSection = demoSection;
    }

    public String getSessionTitle() {
        return sessionTitle;
    }

    public void setSessionTitle(String sessionTitle) {
        this.sessionTitle = sessionTitle;
    }

    public String getSessionDuration() {
        return sessionDuration;
    }

    public void setSessionDuration(String sessionDuration) {
        this.sessionDuration = sessionDuration;
    }
}
