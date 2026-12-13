// Same strategy as Company_oli.js, written in modern JavaScript.
const MENU = [
	{ name: 'kebab', ingredients: ['CHICKEN_MEAT', 'SALAD', 'BREAD'], price: 5 },
	{ name: 'kebab-extra', ingredients: ['CHICKEN_MEAT', 'SALAD', 'BREAD', 'SPICES'], price: 15 },
];

class Shopper {
	#daily = new Map([['CHICKEN_MEAT', 100], ['SALAD', 100], ['BREAD', 100], ['SPICES', 50]]);

	order(grocer) {
		for (const [food, units] of this.#daily) {
			grocer.order(food, units);
		}
	}
}
const shopper = new Shopper();

const hireCheapest = (profiles, job, est) => {
	if (company.humanResources.getEmployees(job).size() === 0) {
		profiles.subList(job).sortBySalary().get(0)?.offer(est);
	}
};

company.launch = () => {
	for (const { name, ingredients, price } of MENU) {
		company.menu.add(name, [...ingredients], price);
	}
	console.log('ready:', MENU.map(({ name }) => name).join(', '));
};

company.realEstateAgent = (profiles) => {
	if (company.establishments.length === 0) {
		profiles.sortByLeaseCost().get(0).tryLease(100);
	}
};

company.humanResources.hiringProcess = (profiles) => {
	const [est] = company.establishments;
	if (est) {
		['CHEF', 'WAITER'].forEach((job) => hireCheapest(profiles, job, est));
	}
};

company.doMonthly = () => {
	company.establishments[0]?.buyInteriorAccessoriesNotExist('COUNTER');
};

company.doWeekly = () => {
	console.log(`establishments: ${company.establishments.length}, cash: ${Math.round(company.cash ?? 0)}`);
};

company.doDaily = () => shopper.order(company.grocer);

company.foodDelivery = (foodUnits) => {
	for (const foodUnit of foodUnits) {
		foodUnit.distributeEqually();
	}
};
