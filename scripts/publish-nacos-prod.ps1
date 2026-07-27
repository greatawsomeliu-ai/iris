param(
  [string]$NacosHost = "127.0.0.1:8848",
  [string]$Username = "nacos",
  [string]$Password = "changeme",
  [string]$SrcTenant = "iris-dev",
  [string]$DstTenant = "iris-prod",
  [string]$Group = "DEFAULT_GROUP",
  # Host appearing in iris-dev configs (will be rewritten to Docker service names)
  [string]$DevHost = "127.0.0.1"
)
$ErrorActionPreference = "Stop"
$utf8 = New-Object System.Text.UTF8Encoding $false
$base = "http://$NacosHost/nacos/v1/cs/configs"

$dataIds = @(
  "iris-self.yml","shard-mysql.yml","shard-redis.yml","shard-mybatis-plus.yml",
  "shard-spring.yml","shard-rabbitMQ.yml",
  "iris-system.yml","iris-file.yml","iris-document.yml","iris-review.yml",
  "iris-agent.yml","iris-msg.yml",
  "iris-agent-prompt-qa.txt","iris-agent-prompt-document.txt",
  "iris-agent-prompt-ticket.txt","iris-agent-prompt-intent.txt"
)

function Get-Config([string]$tenant, [string]$dataId) {
  $q = "dataId=$([uri]::EscapeDataString($dataId))&group=$([uri]::EscapeDataString($Group))&tenant=$([uri]::EscapeDataString($tenant))&username=$([uri]::EscapeDataString($Username))&password=$([uri]::EscapeDataString($Password))"
  try {
    $wc = New-Object System.Net.WebClient
    $wc.Encoding = $utf8
    return $wc.DownloadString("$base`?$q")
  } catch {
    return $null
  }
}

function Publish-Config([string]$tenant, [string]$dataId, [string]$content, [string]$type) {
  $pairs = @(
    "dataId=$([uri]::EscapeDataString($dataId))",
    "group=$([uri]::EscapeDataString($Group))",
    "tenant=$([uri]::EscapeDataString($tenant))",
    "type=$([uri]::EscapeDataString($type))",
    "content=$([uri]::EscapeDataString($content))",
    "username=$([uri]::EscapeDataString($Username))",
    "password=$([uri]::EscapeDataString($Password))"
  )
  $body = [string]::Join("&", $pairs)
  $bytes = $utf8.GetBytes($body)
  $req = [System.Net.HttpWebRequest]::Create($base)
  $req.Method = "POST"
  $req.ContentType = "application/x-www-form-urlencoded; charset=UTF-8"
  $req.ContentLength = $bytes.Length
  $stream = $req.GetRequestStream()
  $stream.Write($bytes, 0, $bytes.Length)
  $stream.Close()
  $resp = $req.GetResponse()
  $reader = New-Object System.IO.StreamReader($resp.GetResponseStream(), $utf8)
  $result = $reader.ReadToEnd()
  $reader.Close()
  $resp.Close()
  return $result
}

function Rewrite-Hosts([string]$text, [string]$dataId) {
  if ([string]::IsNullOrEmpty($text)) { return $text }
  $h = $DevHost
  $t = $text
  $t = $t.Replace("jdbc:mysql://$h", "jdbc:mysql://mysql_server")
  $t = $t.Replace("${h}:8848", "nacos:8848")
  $t = $t.Replace("${h}:3306", "mysql_server:3306")
  $t = $t.Replace("${h}:6379", "redis_server:6379")
  $t = $t.Replace("${h}:5672", "mq:5672")
  $t = $t.Replace("${h}:9000", "minio:9000")
  $t = $t.Replace("${h}:9001", "minio:9001")
  $t = $t.Replace("redis://$h", "redis://redis_server")
  $t = $t.Replace("http://${h}:9000", "http://minio:9000")
  $t = $t.Replace("http://${h}:9001", "http://minio:9001")
  $t = $t.Replace("http://minio_server:9000", "http://minio:9000")
  $t = $t.Replace("http://minio_server:9001", "http://minio:9001")
  $t = $t.Replace("minio_server:9000", "minio:9000")
  $t = $t.Replace("minio_server:9001", "minio:9001")
  if ($dataId -match "redis") {
    $t = $t.Replace($h, "redis_server")
  } elseif ($dataId -match "rabbit") {
    $t = $t.Replace($h, "mq")
  } elseif ($dataId -match "mysql") {
    $t = $t.Replace($h, "mysql_server")
  }
  if ($t.Contains($h)) {
    Write-Warning "Still contains $h in $dataId"
  }
  return $t
}

Write-Host "Publishing configs $SrcTenant -> $DstTenant (rewrite host $DevHost)"
foreach ($id in $dataIds) {
  $raw = Get-Config $SrcTenant $id
  if (-not $raw) {
    Write-Host "SKIP missing $id"
    continue
  }
  $isTxt = $id.EndsWith(".txt")
  $type = if ($isTxt) { "text" } else { "yaml" }
  $content = if ($isTxt) { $raw } else { Rewrite-Hosts $raw $id }
  $r = Publish-Config $DstTenant $id $content $type
  Write-Host "OK $id => $r"
}
Write-Host "Done."
