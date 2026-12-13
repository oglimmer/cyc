/**
 * The hooks of your script. Write them in one object and export it. Every hook is optional.
 * Every hook gets a {@link Game} first: take it apart to get what you need, e.g. <code>daily({ company }, stats)</code>.
 * The line <code>/** @type {Hooks} *&#47;</code> above <code>export default</code> turns on autocomplete in the editor.
 * The engine runs a script in this style only if a line starts with "export default". A script cannot import anything.
 * @typedef {Object} Hooks
 * @property {function(Game)} [launch] Called once at the start of the game. Set up your menu here.
 * @property {function(Game, RealEstateProfiles)} [realEstate] Called at the start of each month. Rent or buy restaurants.
 * @property {function(Game, ApplicationProfiles)} [hiring] Called at the start of each month. Hire chefs, waiters and managers.
 * @property {function(Game)} [monthly] Called at the start of each month.
 * @property {function(Game)} [weekly] Called at the start of each week.
 * @property {function(Game, DailyStatistics)} [daily] Called at the start of each day, with the statistics of the day before.
 * @property {function(Game, FoodDelivery)} [foodDelivery] Called each day. Send the delivered food to your restaurants.
 * @example
 * export default {
 *     launch({ company }) {
 *         company.menu.add("Kebab", [Food.CHICKEN_MEAT, Food.BREAD], 3);
 *     },
 *     daily({ company }, stats) {
 *         company.grocer.order(Food.CHICKEN_MEAT, 100);
 *     },
 * };
 */

/**
 * All food names: SALAD, TOMATO, ONION, BREAD, LAMB_MEAT, CHICKEN_MEAT, BEEF_MEAT, CABBAGE, SPICES, GARLIC_SAUCE.
 * Use them like Food.CHICKEN_MEAT. A typo like Food.CHIKEN throws an error. Only in scripts with "export default".
 * @type {Object}
 */
var Food;

/**
 * All job names: CHEF, WAITER, MANAGER. Use them like Job.CHEF. Only in scripts with "export default".
 * @type {Object}
 */
var Job;

/**
 * All interior accessory names: TABLE, CHAIR, COUNTER, VERTICAL_ROTISSERIE, TOASTER, OVEN, COFFEE_MACHINE, BEVERAGE_COOLER, FRIDGE.
 * Use them like Accessory.COUNTER. Only in scripts with "export default".
 * @type {Object}
 */
var Accessory;


/** 
 * <b>Old style only.</b> Scripts without "export default" get their company in this global variable and set callbacks on it
 * (launch, realEstateAgent, humanResources.hiringProcess, doMonthly, doWeekly, doDaily, foodDelivery). New scripts use game.company.
 * @type {Company}
 */
var company;

/** 
 * Log information during a game, e.g. console.log("..."). The game runs in the background: read the log in the game run details.
 * @type {Console}
 */
var console;

