param(
    [string]$InPort = "",
    [string]$OutPort = "",
    [switch]$SelfTest
)

$ErrorActionPreference = "Stop"

function Show-Bytes([byte[]]$bytes) {
    return (($bytes | ForEach-Object { $_.ToString("X2") }) -join " ")
}

function Test-FrameLrc([byte[]]$frame) {
    $lrc = 0
    for ($i = 1; $i -lt $frame.Length - 1; $i++) {
        $lrc = $lrc -bxor $frame[$i]
    }
    return $lrc -eq $frame[$frame.Length - 1]
}

function Convert-Type54([byte[]]$frame) {
    if ($frame.Length -lt 5 -or $frame[0] -ne 0x02) {
        return $frame
    }
    $length = ([int]$frame[1] -shl 8) -bor [int]$frame[2]
    if ($frame.Length -ne (4 + $length)) {
        return $frame
    }
    if (-not (Test-FrameLrc $frame)) {
        return $frame
    }
    if ($frame[3] -ne 0x54) {
        return $frame
    }
    $out = [byte[]]::new($frame.Length)
    [Array]::Copy($frame, $out, $frame.Length)
    $out[3] = 0x50
    $lrc = 0
    for ($i = 1; $i -lt $out.Length - 1; $i++) {
        $lrc = $lrc -bxor $out[$i]
    }
    $out[$out.Length - 1] = [byte]$lrc
    return $out
}

function Convert-Stream([byte[]]$inputBytes) {
    $out = New-Object System.Collections.Generic.List[byte]
    $index = 0
    while ($index -lt $inputBytes.Length) {
        if ($inputBytes[$index] -ne 0x02) {
            $out.Add($inputBytes[$index])
            $index++
            continue
        }
        if ($index + 3 -gt $inputBytes.Length) {
            break
        }
        $length = ([int]$inputBytes[$index + 1] -shl 8) -bor [int]$inputBytes[$index + 2]
        $size = 4 + $length
        if ($length -gt 64 -or $index + $size -gt $inputBytes.Length) {
            $out.Add($inputBytes[$index])
            $index++
            continue
        }
        $frame = New-Object byte[] $size
        [Array]::Copy($inputBytes, $index, $frame, 0, $size)
        $converted = Convert-Type54 $frame
        $out.AddRange([byte[]]$converted)
        $index += $size
    }
    return [byte[]]$out.ToArray()
}

if ($SelfTest) {
    $samples = @(
        @{
            Input = [byte[]](0x02, 0x00, 0x09, 0x54, 0x11, 0x11, 0x22, 0x22, 0x33, 0x33, 0x44, 0x44, 0x5D)
            Expect = [byte[]](0x02, 0x00, 0x09, 0x50, 0x11, 0x11, 0x22, 0x22, 0x33, 0x33, 0x44, 0x44, 0x59)
        },
        @{
            Input = [byte[]](0x02, 0x00, 0x09, 0x54, 0x00, 0x00, 0x00, 0x00, 0x52, 0xA7, 0x6A, 0xE0, 0x22)
            Expect = [byte[]](0x02, 0x00, 0x09, 0x50, 0x00, 0x00, 0x00, 0x00, 0x52, 0xA7, 0x6A, 0xE0, 0x26)
        }
    )
    foreach ($sample in $samples) {
        $actual = Convert-Stream $sample.Input
        $same = ($actual.Length -eq $sample.Expect.Length)
        if ($same) {
            for ($i = 0; $i -lt $actual.Length; $i++) {
                if ($actual[$i] -ne $sample.Expect[$i]) {
                    $same = $false
                }
            }
        }
        if (-not $same) {
            throw ("self-test failed: " + (Show-Bytes $actual))
        }
        Write-Output (Show-Bytes $sample.Input)
        Write-Output (Show-Bytes $actual)
    }
    Write-Output "self-test ok"
    exit 0
}

if ($InPort -eq "" -or $OutPort -eq "") {
    throw "InPort and OutPort are required. Example: .\rewrite-frame.ps1 -InPort COM17 -OutPort COM18"
}
if ($InPort -eq $OutPort) {
    throw "InPort and OutPort must be different ports."
}

$reader = New-Object System.IO.Ports.SerialPort $InPort, 9600, 'None', 8, 'One'
$mcu = New-Object System.IO.Ports.SerialPort $OutPort, 9600, 'None', 8, 'One'
$reader.ReadTimeout = 200
$reader.Open()
$mcu.Open()
Write-Output "rewrite 54 -> 50: $InPort -> $OutPort"

$pending = New-Object System.Collections.Generic.List[byte]
try {
    while ($true) {
        $count = $reader.BytesToRead
        if ($count -le 0) {
            Start-Sleep -Milliseconds 20
            continue
        }
        $chunk = New-Object byte[] $count
        [void]$reader.Read($chunk, 0, $count)
        $pending.AddRange($chunk)
        $raw = $pending.ToArray()
        $converted = Convert-Stream $raw
        if ($converted.Length -gt 0) {
            $mcu.Write($converted, 0, $converted.Length)
            Write-Output ((Get-Date -Format "HH:mm:ss") + " " + (Show-Bytes $converted))
        }
        $used = 0
        $index = 0
        while ($index -lt $raw.Length) {
            if ($raw[$index] -ne 0x02) {
                $used = $index + 1
                $index++
                continue
            }
            if ($index + 3 -gt $raw.Length) {
                break
            }
            $length = ([int]$raw[$index + 1] -shl 8) -bor [int]$raw[$index + 2]
            $size = 4 + $length
            if ($length -gt 64 -or $index + $size -gt $raw.Length) {
                if ($length -gt 64) {
                    $used = $index + 1
                    $index++
                    continue
                }
                break
            }
            $used = $index + $size
            $index += $size
        }
        $pending.RemoveRange(0, $used)
    }
}
finally {
    if ($reader.IsOpen) { $reader.Close() }
    if ($mcu.IsOpen) { $mcu.Close() }
}
