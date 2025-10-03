@echo off


echo Lancement de l'application serveur...
echo Usage: run-serveur.bat [port] [repertoire_source] [repertoire_classes] [fichier_traces]

set PORT=%1
set REPERTOIRE_SOURCE=%2
set REPERTOIRE_CLASSES=%3
set FICHIER_TRACES=%4

if "%PORT%"=="" set PORT=8080
if "%REP_SOURCE%"=="" set REP_SOURCE=.\src
if "%REP_CLASSES%"=="" set REP_CLASSES=.\classes
if "%FICHIER_TRACES%"=="" set FICHIER_TRACES=traces_serveur.txt

echo Port: %PORT%
echo Répertoire source: %REP_SOURCE%
echo Répertoire classes: %REP_CLASSES%
echo Fichier traces: %FICHIER_TRACES%

java -cp .;classes ApplicationServeur %PORT% %REP_SOURCE% %REP_CLASSES% %FICHIER_TRACES%

pause

REM run-server.bat 8080 .\src .\classes traces_serveur.txt