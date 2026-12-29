cmake_minimum_required(VERSION 3.18.1)
project("gameengine")

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(
    gameengine
    SHARED
    game_engine.cpp
)

find_library(log-lib log)
find_library(android-lib android)
find_library(gles2-lib GLESv2)

target_link_libraries(
    gameengine
    ${log-lib}
    ${android-lib}
    ${gles2-lib}
)
