#!/bin/bash
# Prints the lines for the MikroTik terminal: a user that may only read, only from this VPS, and leave for this VPS to read the OLT.
. /etc/airlinks-live.env; . /etc/airlinks-alert.env; ME=$(ip -4 route get "$ROUTER_IP" | grep -oP 'src \K[0-9.]+')
cat <<R

/user remove [find name="$ROS_USER"]
/user group remove [find name="live-read"]
/user group add name="live-read" policy=read,api comment="Airlinks VPS, read only"
/user add name="$ROS_USER" group="live-read" address=$ME/32 password="$ROS_PASS" comment="Airlinks VPS, read only"
{ :local s [:pick [/ip service find where name="api"] 0]; :local a [/ip service get \$s address]; :if ([:len \$a] > 0 && [:typeof [:find [:tostr \$a] "$ME"]] = "nil") do={ /ip service set \$s address=(\$a,"$ME/32") } }
/ip firewall filter remove [find comment="OLT SNMP for Airlinks VPS"]
/ip firewall filter add chain=forward action=accept protocol=udp src-address=$ME dst-address=$OLT_IP dst-port=161 comment="OLT SNMP for Airlinks VPS" place-before=[find comment="OLT SNMP only from this router"]
:put "Airlinks: done"

R
