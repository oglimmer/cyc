package de.oglimmer.cyc.api;

import de.oglimmer.cyc.util.PublicAPI;

import lombok.Getter;
import lombok.Setter;

public class Employee implements IEmployee {

	@Getter
	private String name;

	@Getter
	private int qualification;

	@Getter
	private JobPosition jobPosition;

	@Getter
	private int salary;

	@Getter
	@Setter
	private Establishment establishment;

	public Employee(String name, Establishment est, int qualification, JobPosition jobPosition, int salary) {
		super();
		this.name = name;
		this.qualification = qualification;
		this.jobPosition = jobPosition;
		this.salary = salary;
		this.establishment = est;
	}

	/** Same as company.humanResources.layOff(employee). */
	@PublicAPI
	public void layOff() {
		establishment.getParent().getHumanResources().layOff(this);
	}

	@Override
	public String toString() {
		return "Employee [name=" + name + ", qualification=" + qualification + ", jobPosition=" + jobPosition
				+ ", salary=" + salary + ", establishment=" + establishment.getAddress() + "]";
	}

}
