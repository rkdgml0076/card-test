param(
    [Parameter(Mandatory = $true)]
    [string]$Port
)

$frame = [byte[]](0x02, 0x00, 0x09, 0x50, 0x00, 0x00, 0x00, 0x00, 0x52, 0xA7, 0x6A, 0xE0, 0x26)
$serial = New-Object System.IO.Ports.SerialPort $Port, 9600, 'None', 8, 'One'
$serial.Open()
$serial.Write($frame, 0, $frame.Length)
$serial.Close()
Write-Output "sent 02 00 09 50 00 00 00 00 52 A7 6A E0 26"
