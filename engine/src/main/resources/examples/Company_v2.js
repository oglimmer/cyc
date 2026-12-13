// A v2 script: one object with hooks, exported with `export default`.
const RECIPE = [Food.CHICKEN_MEAT, Food.BREAD, Food.ONION, Food.GARLIC_SAUCE];
const STOCK = {
    [Food.CHICKEN_MEAT]: { min: 750, reBuy: 2800 },
    [Food.BREAD]:        { min: 400, reBuy: 1800 },
    [Food.ONION]:        { min: 400, reBuy: 1800 },
    [Food.GARLIC_SAUCE]: { min: 400, reBuy: 1800 },
};
const FURNITURE = [Accessory.COUNTER, Accessory.VERTICAL_ROTISSERIE, Accessory.TOASTER,
                   Accessory.COFFEE_MACHINE, Accessory.BEVERAGE_COOLER];

// one restaurant for the first 6 months, then two
const wanted = (game) => (game.month > 6 ? 2 : 1);

const staff = (est, applicants) => {
    for (const job of [Job.WAITER, Job.CHEF]) {
        const [cur, ...extra] = est.getEmployees(job);
        extra.forEach(e => e.layOff());
        const best = applicants.subList(job).sortByQualification().highest;
        if (cur && cur.salary > best.desiredSalary && best.qualification >= cur.qualification) {
            best.offer(est, best.desiredSalary + 5);
        }
    }
    for (const job of [Job.WAITER, Job.CHEF, Job.MANAGER]) {
        if (est.getEmployees(job).length === 0) {
            const ap = applicants.subList(job).sortByQualification().highest;
            ap.offer(est, ap.desiredSalary + 5);
        }
    }
};

export default {
    launch({ company, console, month }) {
        company.menu.add("2:2 Kebab", RECIPE, 7.5);
        company.menu.add("Rambo-Kebab", [Food.CHICKEN_MEAT, ...RECIPE], 12.5);
        console.log("v2 ready, month", month);
    },

    realEstate(game, offers) {
        const { establishments } = game.company;
        if (establishments.length < wanted(game)) {
            const bribe = establishments.length === 0 ? 1000 + Math.random() * 1000 : 0;
            offers.sortByLeaseCost().lowest.tryLease(bribe);
        }
    },

    hiring(game, applicants) {
        game.company.establishments.slice(0, wanted(game)).forEach(est => staff(est, applicants));
    },

    monthly({ company, console, month }) {
        const n = company.establishments.length;
        if (n === 1 || n === 2) {
            company.establishments[n - 1].buyInteriorAccessoriesNotExist(...FURNITURE);
        }
        console.log(`month ${month}: establishments ${n}`);
    },

    daily({ company, console }, stats) {
        const stock = (food) => company.establishments.reduce((sum, est) => sum + est.getTotalFoodUnits(food), 0);

        console.stat("Served Units", stats.servedUnits);
        console.stat("Guests left", stats.guestsLeft);
        console.stat("CHICKEN_MEAT", stock(Food.CHICKEN_MEAT));

        for (const [food, { min, reBuy }] of Object.entries(STOCK)) {
            if (stock(food) < min) {
                company.grocer.order(food, reBuy * company.establishments.length);
            }
        }
    },

    foodDelivery(game, delivery) {
        for (const unit of delivery) {
            unit.distributeEqually();
        }
    },
};
