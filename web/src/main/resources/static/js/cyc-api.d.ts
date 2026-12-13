// Types of the game API, for autocomplete in the code editor only. Keep in step with the API docs: static/apidocs/index.html.

type FoodName = "SALAD" | "TOMATO" | "ONION" | "BREAD" | "LAMB_MEAT" | "CHICKEN_MEAT" | "BEEF_MEAT" | "CABBAGE" | "SPICES" | "GARLIC_SAUCE";
type JobName = "CHEF" | "WAITER" | "MANAGER";
type AccessoryName = "TABLE" | "CHAIR" | "COUNTER" | "OVEN" | "FRIDGE" | "TOASTER" | "COFFEE_MACHINE" | "BEVERAGE_COOLER" | "VERTICAL_ROTISSERIE";

/** All food names, e.g. Food.CHICKEN_MEAT. A typo like Food.CHIKEN throws an error. */
declare const Food: { readonly [K in FoodName]: K };
/** All job names: Job.CHEF, Job.WAITER, Job.MANAGER. */
declare const Job: { readonly [K in JobName]: K };
/** All interior accessory names, e.g. Accessory.COUNTER. */
declare const Accessory: { readonly [K in AccessoryName]: K };

interface JIterator<T> {
    hasNext(): boolean;
    next(): T;
}

/** A Java list: works like a read-only array (length, [i], for...of) and has the Java methods too. */
interface JList<T> extends ReadonlyArray<T> {
    readonly empty: boolean;
    size(): number;
    get(index: number): T;
    iterator(): JIterator<T>;
    each(forEachElement: (element: T) => void): void;
}

/** A game container: use for...of, get(i), size() or each(fn). */
interface Container<T> extends Iterable<T> {
    size(): number;
    get(index: number): T;
    iterator(): JIterator<T>;
    each(forEachElement: (element: T) => void): void;
}

/** The first argument of every hook. You can also take it apart: daily({ company, console, month }, stats). */
interface Game {
    /** Your company. */
    company: Company;
    console: GameConsole;
    /** Days played so far, counted over all years. 1 on the first business day. */
    day: number;
    /** Months started so far, counted over all years. 1 in the first month, 0 during the first launch. */
    month: number;
}

/** The hooks of your script. Every hook is optional. */
interface Hooks {
    /** Called once at the start of the game. */
    launch?(game: Game): void;
    /** Called at the start of each month. */
    realEstate?(game: Game, offers: RealEstateProfiles): void;
    /** Called at the start of each month. */
    hiring?(game: Game, applicants: ApplicationProfiles): void;
    /** Called at the start of each month. */
    monthly?(game: Game): void;
    /** Called at the start of each week. */
    weekly?(game: Game): void;
    /** Called at the start of each day. stats: the statistics of the day before. */
    daily?(game: Game, stats: DailyStatistics): void;
    /** Called each day after daily. */
    foodDelivery?(game: Game, delivery: FoodDelivery): void;
}

interface Company {
    /** The human resources department in your company. */
    humanResources: HumanResources;
    /** All of your restaurants. */
    establishments: JList<Establishment>;
    /** Your grocer, to buy the fresh food you need every day. */
    grocer: Grocer;
    /** Your menu, the same in all of your restaurants. */
    menu: Menu;
    /** Your cash. You go bankrupt when you need more than you have. The game starts with 50,000. Read-only. */
    readonly cash: number;
    /** All your restaurants in a city. */
    getEstablishments(city: string): JList<Establishment>;
    /** Old-style (v1) callbacks. */
    launch: () => void;
    doDaily: (dailyStatistics: DailyStatistics) => void;
    doWeekly: () => void;
    doMonthly: () => void;
    realEstateAgent: (realEstateProfiles: RealEstateProfiles) => void;
    foodDelivery: (foodDelivery: FoodDelivery) => void;
}

interface GameConsole {
    log(logMessage: any): void;
    /** Draws your own daily graph (5 max). */
    stat(name: string, value: number): void;
    setDayStatistic(type: number, value: number): void;
    setDayStatisticDescription(type: number, description: string): void;
}

interface DailyStatistics {
    rottenUnits: number;
    servedUnits: number;
    guests: number;
    guestsTotal: number;
    guestsLeft: number;
    guestsOutOfIng: number;
    missingIngredients: number;
    getRottenUnitsPerFood(food: FoodName): number;
    getServedUnitsPerMenu(menu: string): number;
    getServedUnitsPerEstablishment(establishment: string): number;
    getGuestsTotalPerCity(city: string): number;
    getGuestsPerEstablishment(establishment: string): number;
    getGuestsLeftPerEstablishment(establishment: string): number;
    getGuestsOutOfIngPerEstablishment(establishment: string): number;
    getMissingIngredientsPerFood(food: FoodName): number;
    /** Data per food, with a get method. */
    getMissingIngredientsPerEstablishment(establishment: Establishment | string): { get(food: FoodName): number };
}

interface DataPair {
    name: string;
    value: number;
}

interface Employee {
    name: string;
    qualification: number;
    jobPosition: JobName;
    salary: number;
    establishment: Establishment;
    layOff(): void;
}

interface ApplicationProfile {
    name: string;
    qualification: number;
    jobPosition: JobName;
    desiredSalary: number;
    /** Offer the job. salary is optional. */
    offer(establishment: Establishment, salary?: number): void;
}

interface ApplicationProfiles extends Container<ApplicationProfile> {
    lowest: ApplicationProfile;
    highest: ApplicationProfile;
    /** A new list with only this job position. */
    subList(jobPosition: JobName): ApplicationProfiles;
    sortByQualification(): ApplicationProfiles;
    sortBySalary(): ApplicationProfiles;
}

interface Establishment {
    address: string;
    salePrice: number;
    leaseCost: number;
    locationQuality: number;
    locationSize: number;
    rented: boolean;
    interiorAccessories: JList<AccessoryName>;
    storedFoodUnits: JList<FoodUnit>;
    employees: JList<Employee>;
    buy(): void;
    buyInteriorAccessories(...interiorAccessory: AccessoryName[]): void;
    buyInteriorAccessoriesNotExist(...interiorAccessory: AccessoryName[]): void;
    sendFood(foodUnit: FoodUnit): void;
    vacate(): void;
    sell(): void;
    layOffAllEmployees(): void;
    sellInteriorAccessories(): void;
    getEmployees(jobPosition: JobName): JList<Employee>;
    getTotalFoodUnits(foodName: FoodName): number;
}

interface FoodDelivery extends Container<FoodUnit> {}

interface FoodUnit {
    units: number;
    food: FoodName;
    pullDate: number;
    /** A new FoodUnit, or null if units is larger than the units available. */
    split(units: number): FoodUnit | null;
    distributeEqually(): void;
}

interface Grocer {
    getPrice(food: FoodName, units: number): number;
    order(food: FoodName, units: number): void;
    bulkOrder(food: FoodName, units: number, days: number): void;
}

interface HumanResources {
    hiringProcess: (applicationProfiles: ApplicationProfiles) => void;
    employees: JList<Employee>;
    getEmployees(jobProfile: JobName): JList<Employee>;
    layOff(employee: Employee): void;
    layOffAll(establishment: Establishment): void;
}

interface Menu extends Container<MenuEntry> {
    add(name: string, ingredients: FoodName[], price: number): void;
    remove(name: string): void;
}

interface MenuEntry {
    name: string;
    ingredients: JList<FoodName>;
    price: number;
    addIngredient(food: FoodName): void;
    removeIngredient(food: FoodName): void;
}

interface RealEstateProfile {
    city: string;
    salePrice: number;
    leaseCost: number;
    locationQuality: number;
    locationSize: number;
    tryLease(bribe: number): void;
    tryAcquisition(bribe: number): void;
}

interface RealEstateProfiles extends Container<RealEstateProfile> {
    citiesToRestaurants: JList<DataPair>;
    lowest: RealEstateProfile;
    highest: RealEstateProfile;
    sortByLeaseCost(): RealEstateProfiles;
    sortBySalePrice(): RealEstateProfiles;
    sortByLocationQuality(): RealEstateProfiles;
    sortByLocationSize(): RealEstateProfiles;
}

/** Old-style (v1) scripts: your company. */
declare var company: Company;
/** Old-style (v1) scripts: the console. */
declare var console: GameConsole;
