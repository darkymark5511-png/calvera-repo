cmake_minimum_required(VERSION 3.22.1)
project(calvera_native LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

add_library(calvera_native SHARED calvera_native.cpp)

target_compile_options(calvera_native PRIVATE
    -O3
    -fno-exceptions
    -fno-rtti
    -fvisibility=hidden
    -Wall
    -Wextra
)

find_library(log-lib log)
target_link_libraries(calvera_native ${log-lib} m)
