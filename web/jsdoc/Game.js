/**
 * The first argument of every hook in a script with "export default", for example daily(game, stats).
 * You can also take it apart: daily({ company, console, month }, stats).
 * 
 * @class 
 * @constructor
 */
function Game() {

	/**
	 * Your company. The same object as the global variable company.
	 * 
	 * @type {Company}
	 */
	this.company;

	/**
	 * The console. The same object as the global variable console.
	 * 
	 * @type {Console}
	 */
	this.console;

	/**
	 * Days played so far, counted over all years. 1 on the first business day.
	 * 
	 * @type {Number}
	 */
	this.day;

	/**
	 * Months started so far, counted over all years. 1 in the first month, 0 during the first launch.
	 * 
	 * @type {Number}
	 */
	this.month;
}
