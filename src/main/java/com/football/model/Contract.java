package com.football.model;

import java.time.LocalDate;

/**
 * Employment contract held by a ClubMember (0..1 active contract).
 */
public class Contract {

    private String contractId;
    private String contractType;
    private double salary;
    private double performanceBonus;
    private int durationLeftMonths;
    private LocalDate startDate;
    private LocalDate endDate;

    public Contract() {
    }

    public Contract(String contractId, String contractType, double salary, double performanceBonus,
                    int durationLeftMonths, LocalDate startDate, LocalDate endDate) {
        this.contractId = contractId;
        this.contractType = contractType;
        this.salary = salary;
        this.performanceBonus = performanceBonus;
        this.durationLeftMonths = durationLeftMonths;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    /**
     * Checks whether this contract is currently active based on its date range.
     */
    public boolean isContractActive() {
        if (startDate != null && endDate != null) {
            LocalDate today = LocalDate.now();
            return !today.isBefore(startDate) && !today.isAfter(endDate);
        }
        return durationLeftMonths > 0;
    }

    public String getContractId() {
        return contractId;
    }

    public void setContractId(String contractId) {
        this.contractId = contractId;
    }

    public String getContractType() {
        return contractType;
    }

    public void setContractType(String contractType) {
        this.contractType = contractType;
    }

    public double getSalary() {
        return salary;
    }

    public void setSalary(double salary) {
        this.salary = salary;
    }

    public double getPerformanceBonus() {
        return performanceBonus;
    }

    public void setPerformanceBonus(double performanceBonus) {
        this.performanceBonus = performanceBonus;
    }

    public int getDurationLeftMonths() {
        return durationLeftMonths;
    }

    public void setDurationLeftMonths(int durationLeftMonths) {
        this.durationLeftMonths = durationLeftMonths;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    @Override
    public String toString() {
        return "Contract{contractId='" + contractId + "', type='" + contractType
                + "', salary=" + salary + ", active=" + isContractActive() + "}";
    }
}
