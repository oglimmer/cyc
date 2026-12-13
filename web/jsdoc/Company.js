
/**
* Your company. Every hook gets it as game.company. Game entity class.<br/><br/>
* The engine calls your hooks in this order. The higher the number in brackets, the earlier the call. For example,
* on the first day of a month (that does not start a week) the order is: realEstate, hiring, monthly, daily, foodDelivery.<br/><br/>
* <table>
*	<tr><th>once at the start of the game</th><th>start of each month</th><th>start of each week</th><th>start of each day</th></tr>
*	<tr><td>launch (300)</td><td>realEstate (290)</td><td>weekly (190)</td><td>daily (90)</td></tr>
*	<tr><td></td><td>hiring (280)</td><td></td><td>foodDelivery (80)</td></tr>
*	<tr><td></td><td>monthly (270)</td><td></td><td></td></tr>
* </table>
* See <a href="global.html#Hooks">Hooks</a> for how to write them.
*
* @class
* @constructor
*/
function Company() {

	/** 
	* The human resources department in your company
	* @member {HumanResources}
	*/
	this.humanResources;
	/** 
	* A <a href="List.html">list</a> of all of your restaurants
	* @member {List}
	*/
	this.establishments;
	/** 
	* A handle to your grocer (to buy the fresh food you need every day)
	* @member {Grocer}
	*/
	this.grocer;
	/** 
	* menu A handle to your menu you offer in all of your restaurants (you try to build a brank, so you offer the same meals in each of your restaurants)
	* @member {Menu}
	*/
	this.menu;
	/** 
	* Your cash money. You cannot spend more at any time. That means whenever you would need more money, you go bankrupt. The game start with 50,000. Read-only.
	* @member {Number}
	*/
	this.cash = 50000;

	/** 
	* <b>Old style only.</b> In a script with "export default" write the <code>launch</code> hook instead. This gets called once at the start of the game.
	* @member {Function}
	* @example
	* company.launch = function() {
	*	// things you want to do at the start of the game, e.g. define a menu
	* };
	*/
	this.launch = function() {
	};
	/** 
	* <b>Old style only.</b> In a script with "export default" write the <code>daily</code> hook instead. This gets called at the start of each day.
	* @member {Function}
	* @example
	* company.doDaily = function(dailyStatistics) {
	*	// things you want to do each day, like ordering food 
	*	// (via company.grocer) or using 
	*	// dailyStatistics to look at last day's statistics. 
	* };
	*/
	this.doDaily = function(dailyStatistics) {
	};
	/** 
	* <b>Old style only.</b> In a script with "export default" write the <code>weekly</code> hook instead. This gets called at the start of each week.
	* @member {Function}
	* @example
	* company.doWeekly = function() {
		// things you want to do each week
	* };
	*/
	this.doWeekly = function() {
	};
	/** 
	* <b>Old style only.</b> In a script with "export default" write the <code>monthly</code> hook instead. This gets called at the start of each month.
	* @member {Function}
	* @example
	* company.doMonthly = function() {
	*	// things you want to do each month
	* };
	*/
	this.doMonthly = function() {
	};
	/** 
	* <b>Old style only.</b> In a script with "export default" write the <code>realEstate</code> hook instead. This gets called at the start of each month.
	* @member {Function}
	* @example
	* company.realEstateAgent = function(realEstateProfiles) {
	*	// At the start of a month you can buy/rent new locations. 
	*	// Use realEstateProfiles to see what is available.
	* };
	*/
	this.realEstateAgent = function(realEstateProfiles) {
	};
	/** 
	* <b>Old style only.</b> In a script with "export default" write the <code>foodDelivery</code> hook instead. This gets called at the start of each day.
	* @member {Function}
	* @example
	* company.foodDelivery = function(foodDelivery) {
	*	// Each day you get a food delivery and you need to make sure that 
	*	// all locations get what they need by using foodDelivery to 
	*	// distribute the fresh items.
	* };	
	*/
	this.foodDelivery = function(foodDelivery) {
	};



	/**
	* A <a href="List.html">list</a> of all of your restaurants in a particular city.
	*
	* @method 
	* @param {String} city the city name to query
	* @return {List} a list of establishments
	*/
	this.getEstablishments = function(city) {
	};	


}

	
	
	
	
	
	
	
	
	
	
	
	