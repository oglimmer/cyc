cyc (Code Your Company)
========================

LICENSE
-------

GNU LESSER GENERAL PUBLIC LICENSE V3

WHERE TO PLAY
-------------

The game is installed at <a href="https://codeyourrestaurant.com">codeyourrestaurant.com</a>. There are also customized rules in play to make the game even more fun ;)

HOW TO RUN LOCALLY
------------------

1.) install Docker (with Compose)

2.) Optional: edit the rules under rules/src/main/resources/*.groovy, the default rules work for testing

3.) run "docker compose up --build" to build everything and start CouchDB, the engine and the web app

4.) browse to http://localhost:8080/

Build without Docker: Java 21 and Maven, then "mvn install". Player scripts run on GraalJS (latest JavaScript).

DEPLOY (Kubernetes, Helm)
-------------------------

Chart: helm/cyc (engine, web, a CronJob that removes old game runs; CouchDB runs outside the chart).
Settings (cyc.properties) and the impressum image (img.png) are in the SealedSecret helm/sealed-config.yaml.

* ./oglimmer.sh build: build both arm64 images with the private rules (Bitbucket cyc-rules-private), push, restart the pods
* ./oglimmer.sh helm: apply the sealed config, helm upgrade --install
* ./oglimmer.sh seal <cyc.properties> <img.png>: change the settings or the image (then ./oglimmer.sh helm)

Java -D variables
-----------------

* engine-container

	* cyc.debug = true|false, defines if a DebugEngineLoader or EngineLoader should be used by the engine-container
	* cyc.home = path to root of directory to engine-container/engine

* web

	* cyc.home =  <path> where the engine-container is installed. Can have a run.sh to start the engine-container
	* cyc.jmx = enable|disable, defines if the engine-container process should be called with remote JMX flags
	* cyc.remoteDebug = enable|disable, defines if the engine-container process should be called with remote debugging flags

* all

	* cyc.properties = <file> to a property file (format Java properties)
