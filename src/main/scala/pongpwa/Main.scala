package pongpwa

import org.scalajs.dom
import org.scalajs.dom.{CanvasRenderingContext2D, HTMLCanvasElement, KeyboardEvent, PointerEvent}

import scala.scalajs.js
import scala.scalajs.js.annotation.JSExportTopLevel
import scala.collection.mutable

@JSExportTopLevel("PongPwa")
object Main:
  private val canvas = dom.document.getElementById("game").asInstanceOf[HTMLCanvasElement]
  private val ctx = canvas.getContext("2d").asInstanceOf[CanvasRenderingContext2D]
  private val playButton = dom.document.getElementById("play-button").asInstanceOf[dom.HTMLButtonElement]
  private val installButton = dom.document.getElementById("install-button").asInstanceOf[dom.HTMLButtonElement]
  private val statusText = dom.document.getElementById("status-text")

  private var game = Game.initial
  private var lastTime = dom.window.performance.now()
  private var running = false
  private var deferredInstallPrompt: Option[js.Dynamic] = None
  private val activePointers = mutable.Map.empty[Double, Side]

  def main(args: Array[String]): Unit =
    setupCanvas()
    setupInput()
    setupInstallPrompt()
    registerServiceWorker()
    render()
    dom.window.requestAnimationFrame((timestamp: Double) => loop(timestamp))

  private def setupCanvas(): Unit =
    val resize = () =>
      val scale = dom.window.devicePixelRatio
      val rect = canvas.getBoundingClientRect()
      canvas.width = Math.max(1, (rect.width * scale).round.toInt)
      canvas.height = Math.max(1, (rect.height * scale).round.toInt)
      ctx.setTransform(scale, 0, 0, scale, 0, 0)
      game = game.withSize(rect.width, rect.height)
      render()

    dom.window.addEventListener("resize", (_: dom.Event) => resize())
    resize()

  private def setupInput(): Unit =
    playButton.addEventListener(
      "click",
      (_: dom.MouseEvent) =>
        running = !running
        playButton.textContent = if running then "Pause" else "Play"
        statusText.textContent = if running then "Swipe each side" else "Paused"
    )

    canvas.addEventListener(
      "pointerdown",
      (event: PointerEvent) =>
        event.preventDefault()
        val side = pointerSide(event)
        activePointers.update(event.pointerId, side)
        movePaddle(side, event)
    )

    canvas.addEventListener(
      "pointermove",
      (event: PointerEvent) =>
        event.preventDefault()
        activePointers.get(event.pointerId).foreach(side => movePaddle(side, event))
    )

    val finishPointer = (event: PointerEvent) =>
      activePointers.remove(event.pointerId)

    canvas.addEventListener("pointerup", finishPointer)
    canvas.addEventListener("pointercancel", finishPointer)

    canvas.addEventListener(
      "lostpointercapture",
      (event: PointerEvent) =>
        activePointers.remove(event.pointerId)
    )

    dom.window.addEventListener(
      "keydown",
      (event: KeyboardEvent) =>
        val step = Math.max(18, game.height * 0.04)
        event.key match
          case "w" | "W" => game = game.withLeftY(game.leftY - step)
          case "s" | "S" => game = game.withLeftY(game.leftY + step)
          case "ArrowUp" => game = game.withRightY(game.rightY - step)
          case "ArrowDown" => game = game.withRightY(game.rightY + step)
          case " " =>
            running = !running
            playButton.textContent = if running then "Pause" else "Play"
          case _ => ()
    )

  private def setupInstallPrompt(): Unit =
    dom.window.addEventListener(
      "beforeinstallprompt",
      (event: dom.Event) =>
        event.preventDefault()
        deferredInstallPrompt = Some(event.asInstanceOf[js.Dynamic])
        installButton.removeAttribute("hidden")
    )

    installButton.addEventListener(
      "click",
      (_: dom.MouseEvent) =>
        deferredInstallPrompt.foreach(_.prompt())
        deferredInstallPrompt = None
        installButton.setAttribute("hidden", "")
    )

  private def registerServiceWorker(): Unit =
    if js.typeOf(dom.window.navigator.serviceWorker) != "undefined" then
      dom.window.navigator.serviceWorker
        .register("./service-worker.js")
        .toFuture
        .foreach(_ => statusText.textContent = "Ready offline")(scala.concurrent.ExecutionContext.global)

  private def pointerSide(event: PointerEvent): Side =
    val rect = canvas.getBoundingClientRect()
    if event.clientX - rect.left < rect.width / 2 then Side.Left else Side.Right

  private def movePaddle(side: Side, event: PointerEvent): Unit =
    val rect = canvas.getBoundingClientRect()
    val y = event.clientY - rect.top
    game =
      side match
        case Side.Left => game.withLeftY(y)
        case Side.Right => game.withRightY(y)

  private def loop(timestamp: Double): Unit =
    val dt = Math.min(0.033, (timestamp - lastTime) / 1000.0)
    lastTime = timestamp
    if running then game = game.step(dt)
    render()
    dom.window.requestAnimationFrame((nextTimestamp: Double) => loop(nextTimestamp))

  private def render(): Unit =
    val w = game.width
    val h = game.height
    ctx.clearRect(0, 0, w, h)

    ctx.fillStyle = "#101820"
    ctx.fillRect(0, 0, w, h)

    ctx.strokeStyle = "rgba(255, 255, 255, 0.22)"
    ctx.setLineDash(js.Array(10, 12))
    ctx.beginPath()
    ctx.moveTo(w / 2, 0)
    ctx.lineTo(w / 2, h)
    ctx.stroke()
    ctx.setLineDash(js.Array())

    ctx.fillStyle = "#f2d06b"
    ctx.fillRect(game.leftX, game.leftY - game.paddleHeight / 2, game.paddleWidth, game.paddleHeight)

    ctx.fillStyle = "#79d2b8"
    ctx.fillRect(game.rightX, game.rightY - game.paddleHeight / 2, game.paddleWidth, game.paddleHeight)

    ctx.fillStyle = "#f7f7f2"
    ctx.beginPath()
    ctx.arc(game.ballX, game.ballY, game.ballRadius, 0, Math.PI * 2)
    ctx.fill()

    ctx.fillStyle = "rgba(247, 247, 242, 0.86)"
    ctx.font = "700 28px system-ui, sans-serif"
    ctx.textAlign = "center"
    ctx.fillText(s"${game.leftScore}   ${game.rightScore}", w / 2, 42)

enum Side:
  case Left, Right

final case class Game(
    width: Double,
    height: Double,
    leftY: Double,
    rightY: Double,
    ballX: Double,
    ballY: Double,
    ballVX: Double,
    ballVY: Double,
    leftScore: Int,
    rightScore: Int
):
  val paddleWidth = 14.0
  val paddleHeight = Math.max(70.0, height * 0.18)
  val ballRadius = Math.max(8.0, Math.min(width, height) * 0.018)
  val leftX = 28.0
  val rightX = width - 28.0 - paddleWidth

  def withSize(nextWidth: Double, nextHeight: Double): Game =
    copy(width = nextWidth, height = nextHeight)
      .withLeftY(leftY)
      .withRightY(rightY)

  def withLeftY(y: Double): Game =
    copy(leftY = clamp(y, paddleHeight / 2, height - paddleHeight / 2))

  def withRightY(y: Double): Game =
    copy(rightY = clamp(y, paddleHeight / 2, height - paddleHeight / 2))

  def step(dt: Double): Game =
    val nextBallX = ballX + ballVX * dt
    val nextBallY = ballY + ballVY * dt
    val bouncedY =
      if nextBallY - ballRadius <= 0 || nextBallY + ballRadius >= height then -ballVY else ballVY

    val hitsLeft =
      ballVX < 0 &&
        nextBallX - ballRadius <= leftX + paddleWidth &&
        nextBallX + ballRadius >= leftX &&
        nextBallY >= leftY - paddleHeight / 2 &&
        nextBallY <= leftY + paddleHeight / 2

    val hitsRight =
      ballVX > 0 &&
        nextBallX + ballRadius >= rightX &&
        nextBallX - ballRadius <= rightX + paddleWidth &&
        nextBallY >= rightY - paddleHeight / 2 &&
        nextBallY <= rightY + paddleHeight / 2

    if nextBallX < -40 then reset(scoredBy = Side.Right)
    else if nextBallX > width + 40 then reset(scoredBy = Side.Left)
    else
      val newVX =
        if hitsLeft then Math.abs(ballVX) * 1.04
        else if hitsRight then -Math.abs(ballVX) * 1.04
        else ballVX
      val newVY =
        if hitsLeft then bouncedY + ((nextBallY - leftY) / (paddleHeight / 2)) * 90
        else if hitsRight then bouncedY + ((nextBallY - rightY) / (paddleHeight / 2)) * 90
        else bouncedY
      copy(ballX = nextBallX, ballY = clamp(nextBallY, ballRadius, height - ballRadius), ballVX = newVX, ballVY = newVY)

  private def reset(scoredBy: Side): Game =
    val direction = if scoredBy == Side.Right then -1 else 1
    copy(
      ballX = width / 2,
      ballY = height / 2,
      ballVX = 260 * direction,
      ballVY = if Math.random() < 0.5 then -180 else 180,
      leftScore = leftScore + (if scoredBy == Side.Left then 1 else 0),
      rightScore = rightScore + (if scoredBy == Side.Right then 1 else 0)
    )

object Game:
  val initial: Game =
    Game(
      width = 800,
      height = 450,
      leftY = 225,
      rightY = 225,
      ballX = 400,
      ballY = 225,
      ballVX = 260,
      ballVY = 180,
      leftScore = 0,
      rightScore = 0
    )

private def clamp(value: Double, min: Double, max: Double): Double =
  Math.max(min, Math.min(max, value))
