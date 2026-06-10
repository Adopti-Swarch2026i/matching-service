package com.adopti.matching.config

import jakarta.annotation.PostConstruct
import jakarta.annotation.PreDestroy
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

@Component
class ConsulRegistration {

    private val log = LoggerFactory.getLogger(ConsulRegistration::class.java)

    @Value("\${consul.host:consul}")
    private lateinit var consulHost: String

    @Value("\${consul.port:8500}")
    private var consulPort: Int = 8500

    @Value("\${service.name:matching-service}")
    private lateinit var serviceName: String

    @Value("\${service.id:matching-service}")
    private lateinit var serviceId: String

    @Value("\${service.host:matching-service}")
    private lateinit var serviceHost: String

    @Value("\${service.port:8443}")
    private var servicePort: Int = 8443

    private val http: HttpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build()

    @PostConstruct
    fun register() {
        val body = """
            {"ID":"$serviceId","Name":"$serviceName","Address":"$serviceHost","Port":$servicePort,
             "Tags":["spring-boot","kotlin","https","mtls"],
             "Check":{"TCP":"$serviceHost:$servicePort","Interval":"10s","Timeout":"5s",
                      "DeregisterCriticalServiceAfter":"1m"}}
        """.trimIndent()
        try {
            val req = HttpRequest.newBuilder()
                    .uri(URI.create("http://$consulHost:$consulPort/v1/agent/service/register"))
                    .header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString(body))
                    .timeout(Duration.ofSeconds(5))
                    .build()
            val resp = http.send(req, HttpResponse.BodyHandlers.ofString())
            if (resp.statusCode() >= 300) {
                log.warn("Consul register returned status={}", resp.statusCode())
            } else {
                log.info("Registered {} with Consul as {}", serviceId, serviceName)
            }
        } catch (e: Exception) {
            log.warn("Failed to register with Consul: {}", e.message)
        }
    }

    @PreDestroy
    fun deregister() {
        try {
            val req = HttpRequest.newBuilder()
                    .uri(URI.create("http://$consulHost:$consulPort/v1/agent/service/deregister/$serviceId"))
                    .PUT(HttpRequest.BodyPublishers.noBody())
                    .timeout(Duration.ofSeconds(5))
                    .build()
            http.send(req, HttpResponse.BodyHandlers.discarding())
            log.info("Deregistered {} from Consul", serviceId)
        } catch (e: Exception) {
            log.warn("Failed to deregister from Consul: {}", e.message)
        }
    }
}
