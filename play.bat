@echo off
rem SevnQuest Craft light instance. Optional: set SEVNQ_RAM=6G and SEVNQ_USER=YourName
cd /d "%~dp0"
python -I scripts\instance.py launch
