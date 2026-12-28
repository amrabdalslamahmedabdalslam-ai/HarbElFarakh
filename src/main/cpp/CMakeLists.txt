cmake_minimum_required(VERSION 3.4.1)
project(harbelfarakh LANGUAGES CXX)

# C++ source files
add_library( native-lib
             SHARED
             GameLoop.cpp
             EntityManager.cpp
             Physics.cpp
             Collision.cpp
             Renderer.cpp
             WeaponSystem.cpp )

set_target_properties( native-lib PROPERTIES
    CXX_STANDARD 17
    CXX_STANDARD_REQUIRED ON )

# Link against needed libraries
find_library( log-lib log )
target_link_libraries( native-lib
    ${log-lib} )