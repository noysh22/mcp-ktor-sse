    package app

    import io.ktor.http.*
    import io.ktor.serialization.kotlinx.json.*
    import io.ktor.server.application.*
    import io.ktor.server.engine.*
    import io.ktor.server.netty.*
    import io.ktor.server.plugins.contentnegotiation.*
    import io.ktor.server.routing.*
    import io.ktor.server.sse.*
    import io.modelcontextprotocol.kotlin.sdk.Implementation
    import io.modelcontextprotocol.kotlin.sdk.Tool
    import io.modelcontextprotocol.kotlin.sdk.ToolAnnotations
    import io.modelcontextprotocol.kotlin.sdk.TextContent
    import io.modelcontextprotocol.kotlin.sdk.ServerCapabilities
    import io.modelcontextprotocol.kotlin.sdk.server.Server
    import io.modelcontextprotocol.kotlin.sdk.server.ServerOptions
    import io.modelcontextprotocol.kotlin.sdk.server.mcp
    import kotlinx.serialization.json.Json
    import kotlinx.serialization.json.buildJsonObject
    import kotlinx.serialization.json.contentOrNull
    import kotlinx.serialization.json.doubleOrNull
    import kotlinx.serialization.json.jsonPrimitive
    import kotlinx.serialization.json.put
    import kotlinx.coroutines.launch
    import kotlinx.coroutines.CoroutineScope
    import kotlinx.coroutines.SupervisorJob
    import kotlinx.coroutines.Dispatchers

    fun main() {
        embeddedServer(Netty, port = 8080, host = "0.0.0.0") {
            module()
        }.start(wait = true)
    }

    fun configureServer(): Server {
        val impl = Implementation(name = "mcp-ktor-sse", version = "0.1.0")

        val options = ServerOptions(
            capabilities = ServerCapabilities(
                tools = ServerCapabilities.Tools(listChanged = true),
                logging = null,
            ),
            false
        )
        val server = Server(impl, options)

        // Register a simple echo tool using the SDK
        server.addTool(
            "echo",
            "Echo back the provided 'message' argument",
            Tool.Input(
                properties = buildJsonObject {
                    put("message", buildJsonObject { put("type", "string") })
                },
                required = listOf("message")
            ),
            Tool.Output(),
            ToolAnnotations(null, null, null, null, null)
        ) { req ->
            val args = req.arguments
            val message = args["message"]?.jsonPrimitive?.contentOrNull ?: ""
            io.modelcontextprotocol.kotlin.sdk.CallToolResult(
                content = listOf(TextContent(message))
            )
        }

        // Example: strict schema tool that sums two numbers
        val sumInput = Tool.Input(
            properties = buildJsonObject {
                put("a", buildJsonObject { put("type", "number") })
                put("b", buildJsonObject { put("type", "number") })
            },
            required = listOf("a", "b")
        )
        val sumOutput = Tool.Output(
            properties = buildJsonObject {
                put("result", buildJsonObject { put("type", "number") })
            },
            required = listOf("result")
        )
        server.addTool(
            "sum",
            "Return the sum of numbers 'a' and 'b'",
            sumInput,
            sumOutput,
            ToolAnnotations(null, null, null, null, null)
        ) { req ->
            val a = req.arguments["a"]?.jsonPrimitive?.doubleOrNull ?: 0.0
            val b = req.arguments["b"]?.jsonPrimitive?.doubleOrNull ?: 0.0
            val result = a + b
            io.modelcontextprotocol.kotlin.sdk.CallToolResult(
                content = listOf(TextContent("$a + $b = $result")),
                structuredContent = buildJsonObject { put("result", result) }
            )
        }


        return server
    }

    fun Application.module() {
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                    prettyPrint = false
                    encodeDefaults = true
                }
            )
        }
        mcp { configureServer() }
    }

