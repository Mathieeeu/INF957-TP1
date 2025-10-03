@echo off

echo Lancement de l'application client...
echo Usage: run-client.bat [hostname] [port] [fichier_commandes] [fichier_sortie]


set HOSTNAME=%1
set PORT=%2
set FICHIER_COMMANDES=%3
set FICHIER_SORTIE=%4

if "%HOSTNAME%"=="" set HOSTNAME=localhost
if "%PORT%"=="" set PORT=8080
if "%FICHIER_COMMANDES%"=="" set FICHIER_COMMANDES=commandes.txt
if "%FICHIER_SORTIE%"=="" set FICHIER_SORTIE=resultats.txt

echo Hostname: %HOSTNAME%
echo Port: %PORT%
echo Fichier commandes: %FICHIER_COMMANDES%
echo Fichier sortie: %FICHIER_SORTIE%

java -cp .;classes ApplicationClient %HOSTNAME% %PORT% %FICHIER_COMMANDES% %FICHIER_SORTIE%

pause

REM run-client.bat 127.0.0.1 8080 commandes.txt resultats.txt