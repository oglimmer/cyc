#!/bin/sh

jsdoc --help 1>/dev/null
if  [ $? -eq 0 ]; then
	npm install clean-jsdoc-theme@4.3.3
	rm -rf ../src/main/webapp/apidocs/* 
	jsdoc --verbose -d ../src/main/webapp/apidocs/ -c conf.json README.md .
fi

