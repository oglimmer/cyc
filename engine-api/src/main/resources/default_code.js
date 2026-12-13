//click the Tutorial link in the upper right

/** @type {Hooks} */
export default {
    launch({ company }) {
        company.menu.add("Kebab", [Food.CHICKEN_MEAT, Food.BREAD], 3);
    },

    realEstate({ company }, offers) {
        if (company.establishments.length < 1) {
            offers.get(0).tryLease(0);
        }
    },

    hiring({ company }, applicants) {
        const [est] = company.establishments;
        for (const job of [Job.WAITER, Job.CHEF]) {
            if (est && est.getEmployees(job).length < 1) {
                applicants.subList(job).get(0).offer(est);
            }
        }
    },

    monthly({ company }) {
        company.establishments[0]?.buyInteriorAccessoriesNotExist(Accessory.COUNTER);
    },

    daily({ company }, stats) {
        company.grocer.order(Food.CHICKEN_MEAT, 100);
        company.grocer.order(Food.BREAD, 100);
    },

    foodDelivery(game, delivery) {
        for (const foodUnit of delivery) {
            foodUnit.distributeEqually();
        }
    },
};
