import java.nio.file.Files
import java.nio.file.StandardCopyOption

ThisBuild / organization := "dev.local"
ThisBuild / scalaVersion := "3.3.8"
ThisBuild / version := "0.1.0-SNAPSHOT"

lazy val dist = taskKey[File]("Builds the static PWA into dist/.")

lazy val root = (project in file("."))
  .enablePlugins(ScalaJSPlugin)
  .settings(
    name := "pong-pwa",
    libraryDependencies += "org.scala-js" %%% "scalajs-dom" % "2.8.0",
    scalaJSUseMainModuleInitializer := true,
    scalaJSLinkerConfig ~= (_.withModuleKind(ModuleKind.ESModule)),
    dist := {
      val base = baseDirectory.value
      val publicDir = base / "public"
      val outDir = base / "dist"

      def copyTree(from: File, to: File): Unit = {
        if (from.isDirectory) {
          IO.createDirectory(to)
          Option(from.listFiles()).getOrElse(Array.empty).foreach { child =>
            copyTree(child, to / child.getName)
          }
        } else {
          IO.createDirectory(to.getParentFile)
          Files.copy(from.toPath, to.toPath, StandardCopyOption.REPLACE_EXISTING)
        }
      }

      IO.delete(outDir)
      copyTree(publicDir, outDir)
      (Compile / fastOptJS).value
      val linkedDir = target.value / s"scala-${scalaVersion.value}" / s"${name.value}-fastopt"
      IO.copyFile(linkedDir / "main.js", outDir / "app.js")
      IO.copyFile(linkedDir / "main.js.map", outDir / "app.js.map")
      streams.value.log.info(s"PWA written to ${outDir.getAbsolutePath}")
      outDir
    }
  )
