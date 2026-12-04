package com.example.demo;

public class ReviewRequest {
    private String company;
    private String industry;
    private String location;
    private Integer startingSalary;
    private String phase;
    private String place;
    private String interviewDetail;
    private String interviewContent;
    private String advice;

    public String getCompany() { return company; }
    public void setCompany(String company) { this.company = company; }

    public String getIndustry() { return industry; }
    public void setIndustry(String industry) { this.industry = industry; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public Integer getStartingSalary() { return startingSalary; }
    public void setStartingSalary(Integer startingSalary) { this.startingSalary = startingSalary; }

    public String getPhase() { return phase; }
    public void setPhase(String phase) { this.phase = phase; }

    public String getPlace() { return place; }
    public void setPlace(String place) { this.place = place; }

    public String getInterviewDetail() { return interviewDetail; }
    public void setInterviewDetail(String interviewDetail) { this.interviewDetail = interviewDetail; }

    public String getInterviewContent() { return interviewContent; }
    public void setInterviewContent(String interviewContent) { this.interviewContent = interviewContent; }

    public String getAdvice() { return advice; }
    public void setAdvice(String advice) { this.advice = advice; }
}
