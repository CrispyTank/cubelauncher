cmake_minimum_required(VERSION 3.22.1)
project(cubejvm C)

set(CMAKE_C_FLAGS "${CMAKE_C_FLAGS} -O2 -fPIC -Wall")

add_library(cubejvm SHARED cubejvm.c)

find_library(log-lib log)
target_link_libraries(cubejvm ${log-lib} dl)
