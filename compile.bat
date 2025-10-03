@echo off

echo Compilation des classes du projet...

REM classes du projet
javac -cp . Commande.java
javac -cp . ApplicationServeur.java
javac -cp . ApplicationClient.java

REM classes de tests
javac -d classes src\ca\uqac\registraire\*.java

echo Compilation terminee
pause