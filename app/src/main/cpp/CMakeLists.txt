# ============================================================
#  CMakeLists.txt — بناء libharb_engine.so
#  المكونات: JNI Bridge + Game Engine + Procedural Atlas + GLES Renderer
# ============================================================
cmake_minimum_required(VERSION 3.18.1)
project(harb_engine CXX)

add_library(harb_engine SHARED
        native_bridge.cpp
        engine/game_engine.cpp
        engine/atlas.cpp
        engine/renderer.cpp)

target_include_directories(harb_engine PRIVATE
        ${CMAKE_CURRENT_SOURCE_DIR}
        ${CMAKE_CURRENT_SOURCE_DIR}/engine)

target_link_libraries(harb_engine
        android
        log
        EGL
        GLESv2)

target_compile_options(harb_engine PRIVATE
        -O2
        -std=c++17
        -Wall
        -Wextra)
