/**
 * The hooks of your script (the new style). Write them in one object and export it:
 * <pre>
 * export default {
 *     launch(game) {},
 *     realEstate(game, offers) {},      // offers: RealEstateProfiles
 *     hiring(game, applicants) {},      // applicants: ApplicationProfiles
 *     monthly(game) {},
 *     weekly(game) {},
 *     daily(game, stats) {},            // stats: DailyStatistics of the day before
 *     foodDelivery(game, delivery) {},  // delivery: FoodDelivery
 * };
 * </pre>
 * Every hook is optional. The engine runs a script in this style only if a line starts with "export default".
 * Scripts without it use the old style: company.launch = function() {...} and so on. A script cannot import anything.
 * @typedef {Object} Hooks
 */

/**
 * All food names, e.g. Food.CHICKEN_MEAT. Only in scripts with "export default". A typo like Food.CHIKEN throws an error.
 * @type {Object}
 */
var Food;

/**
 * All job names: Job.CHEF, Job.WAITER, Job.MANAGER. Only in scripts with "export default".
 * @type {Object}
 */
var Job;

/**
 * All interior accessory names, e.g. Accessory.COUNTER. Only in scripts with "export default".
 * @type {Object}
 */
var Accessory;


/** 
 * This global variable gives you access to your company. You need to implement callback functions for the 7 members 
 * (launch, realEstateAgent, hiringProcess, doMonthly, doWeekly, doDaily, foodDelivery).
 * @type {Company}
 */
var company;

/** 
 * This global variable gives you access to log (and therefore store) information during a game (which happens in the background).
 * @type {Console}
 */
var console;

