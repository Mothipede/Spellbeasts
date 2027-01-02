#!/bin/sh
# Prepares a fresh cloud container (Ubuntu) to build this mod, run its tests and take its pictures.
# Use it like this from the root of the repository:   . docs/base-mod/setup.sh
if ! [ -d /usr/lib/jvm/java-25-openjdk-amd64 ] || ! command -v Xvfb > /dev/null; then
    apt-get update -qq
    apt-get install -y -qq openjdk-25-jdk-headless xvfb libgl1-mesa-dri libegl1 libglx-mesa0 mesa-vulkan-drivers > /dev/null
fi
export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64
export PATH="$JAVA_HOME/bin:$PATH"
# The pictures need a screen, and software drawing through EGL. With GLX the client doesn't start.
export DISPLAY=:77 LIBGL_ALWAYS_SOFTWARE=1 SDL_VIDEO_FORCE_EGL=1 SDL_VIDEO_X11_FORCE_EGL=1
[ -e /tmp/.X11-unix/X77 ] || (Xvfb :77 -screen 0 1280x720x24 +extension GLX > /dev/null 2>&1 &)
