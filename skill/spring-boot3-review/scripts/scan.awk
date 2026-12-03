# Line based Spring Boot 3 review. Prints "SK035-Rxx file:line message". Lowercase variables only.
function rel(f) {
  if (root != "" && index(f, root "/") == 1) return substr(f, length(root) + 2)
  return f
}
function report(id, ln, msg) {
  print id " " rel(cur) ":" ln " " msg
  found = 1
}
function mask(v) {
  return substr(v, 1, 4) "****"
}
function flush() {
  if (cur != "" && post_line > 0 && idem == 0) {
    report("SK035-R06", post_line, "POST handler without idempotency or duplicate protection evidence in this file.")
  }
}
FNR == 1 {
  flush()
  cur = FILENAME; stateless = 0; prev_c = 0; post_line = 0; idem = 0; tx_line = 0
  is_ctl = 0; is_cfg = (cur ~ /\.(yml|yaml|properties)$/)
}
{
  line = $0
  sub(/^[ \t]+/, "", line)
  if (line ~ /^(\/\/|\*|\/\*|#)/) { prev_c = FNR; next }
}
is_cfg {
  if (line ~ /exposure\.include/ || line ~ /^include:/) {
    if (line ~ /[\[:=, "']\*/ || line ~ /(env|heapdump|threaddump|configprops|shutdown)/) {
      report("SK035-R08", FNR, "Actuator exposes sensitive endpoints over HTTP.")
    }
    next
  }
  if (line ~ /shutdown/ && line ~ /enabled[:=]? *true/) {
    report("SK035-R08", FNR, "The Actuator shutdown endpoint is enabled.")
    next
  }
  low = tolower(line)
  if (low ~ /(password|secret|api[-_]?key|token)/) {
    pos = match(line, /[=:]/)
    if (pos > 0) {
      val = substr(line, pos + 1)
      gsub(/^[ \t]+|[ \t]+$/, "", val)
      gsub(/^["']|["']$/, "", val)
      key = substr(line, 1, pos - 1)
      if (val != "" && val !~ /^\$\{/ && val !~ /^(true|false|[0-9]+)$/) {
        report("SK035-R08", FNR, "Plain-text secret in '" key "' (value masked: " mask(val) ").")
      }
    }
  }
  next
}
/@(Rest)?Controller/ { is_ctl = 1 }
/[Ii]dempoten|[Dd]uplicate/ { idem = 1 }
/@PostMapping|@RequestMapping\(.*RequestMethod\.POST/ { if (post_line == 0) post_line = FNR }
/@Transactional/ { tx_line = FNR; if (is_ctl) report("SK035-R02", FNR, "@Transactional on a controller; move it to the service layer.") ; next }
tx_line > 0 && line !~ /^@/ && line != "" {
  if (line ~ /(^|[ \t])private[ \t]/ && line ~ /\(/) {
    report("SK035-R01", tx_line, "@Transactional on a private method is ignored by the Spring proxy.")
  }
  tx_line = 0
}
/(OneToMany|ManyToMany|ElementCollection)/ && /FetchType\.EAGER/ {
  report("SK035-R03", FNR, "EAGER fetch on a collection loads it on every query.")
}
is_ctl && /\.findAll\(\)/ { report("SK035-R04", FNR, "findAll() without paging in a controller.") }
/anyRequest\(\)\.permitAll\(\)/ { report("SK035-R05", FNR, "anyRequest().permitAll() opens every endpoint.") }
/STATELESS/ { stateless = 1 }
/csrf.*disable/ && prev_c != FNR - 1 && line !~ /\/\// && !stateless { report("SK035-R05", FNR, "CSRF protection is disabled; confirm the API is stateless.") }
END {
  flush()
  exit found ? 1 : 0
}
