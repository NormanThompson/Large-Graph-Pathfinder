# Large Graph Pathfinder
## Purpose of the project:
This project is an implementation of bidirectional
Dijkstra's algorithm that I plan to use in the future for a road network distance mapper. It can work on very large graphs, up
to ~10 million nodes & 15 million edges per GB of ram usage.
I made my own custom JSON parser for this, as well as an implementation
of the Bidirectional Dijkstra search algorithm, and some other basic
functionalities that speed up the search such as components labeling and 
a landmark fallback that ensures no outlier searches increase the runtime too much.
## How it works & Design Decisions:
The project works by breaking down a specifically formatted json file (you can view
an example in the exGraph folder) and storing it as a graph. Inputs are stored in the format viewable
in the exGraph file "query50".

Graphs are broken up into two kinds of components, nodes (or vertices) and edges.

Nodes are the actual locations of the graph, and edges are the routes between them. Edges have a weight, 
which is the distance from one side to the other, and edges connect nodes.

Bidirectional Dijkstra is the search algorithm I chose here, since we have full information
about the location of each (source, target) node pair. This search algorithm runs two instances
of the regular Dijkstra's search algorithm, starting at either side of the search and converging together to find the best
route. On average, this saves a lot of time compared to regular Dijkstra's search (compare the size of a single circle with radius 6
to the size of two circles of radius 3, for example), which makes it a good choice here.
A component array is used to label each node that is connected to each other with a similar label. If two nodes are connected through some route,
then they are labeled with the same component. This is checked before a search is begun, to ensure that no time is wasted on searches in which no route is 
available at all.

Additionally, landmarks are calculated during the preprocessing phase of the search that are used
as a fallback in the case that a search continues past a pre-defined settle_cap. If a large number of 
nodes are settled in a search without a path being found yet, then a route through landmarks (centralized nodes for which distances between them are precomputed)
is used instead, which gives an approximation of the best route instead of the actual best route. This works sort of like driving to a major city to take an airplane
to another major city, and then driving from there to wherever you want to go. It's not the exact best route by distance, but it may be the most efficient to compute.
## How to run it
To run the project, open it up in any viable IDE that handles java & load it as a maven project. Then, simply
run src/java/main with an argument for the input graph. The program will load in the graph and precompute landmarks on a 60 second clock. If the file is too large to process,
it will reject it. If not, then you will be prompted for the file path to the input pairs that you
wish to compute distances on, and once you provide that, it will run the analysis and return you compute time, length, and the number of edges needed to travel to get to the destination.