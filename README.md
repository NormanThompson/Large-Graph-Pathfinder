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
run src/java/Main.java with an argument for the input graph. The program will load in the graph and precompute landmarks on a 60 second clock. If the file is too large to process,
it will reject it. If not, then you will be prompted for the file path to the input pairs that you
wish to compute distances on, and once you provide that, it will run the analysis and return you compute time, length, and the number of edges needed to travel to get to the destination.
## Example run:
Loaded 3,000,000 nodes and 9,000,000 edges (undirected), 7,515 connected components.

96 of 96 landmarks ready; searches fall back to them after 250,000 settled nodes.

Preprocessing finished in 12.52 s, heap in use: 337 MB.

Enter the path to the query file: inputs/input3MCnt30.txt

441827 -> 1569720: length 14121 (24 hops), 11.977 ms

421458 -> 2609193: length 12516 (18 hops), 3.991 ms

1491458 -> 2205088: length 17306 (13 hops), 14.673 ms

786353 -> 2613292: length 11304 (15 hops), 1.557 ms

2823276 -> 1899897: length 13639 (12 hops), 3.710 ms

270752 -> 913273: length 11500 (12 hops), 2.844 ms

2728013 -> 562607: length 11854 (16 hops), 1.393 ms

1757354 -> 507162: length 14417 (18 hops), 2.369 ms

2602149 -> 2238315: length 13728 (11 hops), 4.079 ms

2488195 -> 829832: length 13263 (18 hops), 7.150 ms

2367533 -> 735796: length 19013 (24 hops), 26.585 ms

733451 -> 345610: length 12272 (13 hops), 2.096 ms

1693787 -> 1944802: length 10222 (9 hops), 0.878 ms

1337821 -> 33668: length 12047 (12 hops), 1.931 ms

255610 -> 2002313: length 13155 (12 hops), 1.274 ms

684332 -> 1095198: length 10388 (13 hops), 1.233 ms

191278 -> 1902110: length 12733 (15 hops), 3.333 ms

1102451 -> 570813: length 17291 (19 hops), 2.935 ms

2144135 -> 2085860: length 12672 (11 hops), 3.807 ms

2429118 -> 1440183: length 12701 (17 hops), 1.349 ms

30777 -> 1977884: length 13093 (11 hops), 4.626 ms

330428 -> 2567458: length 16036 (13 hops), 1.163 ms

75452 -> 1855920: length 13059 (18 hops), 2.255 ms

464139 -> 449319: length 12654 (20 hops), 3.605 ms

2430806 -> 1118145: length 13157 (13 hops), 2.906 ms

1022296 -> 337733: length 13492 (20 hops), 2.802 ms

1295202 -> 1424390: length 14491 (11 hops), 6.053 ms

2611752 -> 1692962: length 13417 (14 hops), 2.565 ms

1092444 -> 2702522: length 11028 (16 hops), 1.118 ms

1446028 -> 1027011: length 13192 (16 hops), 1.171 ms

Answered 30 queries (30 exact, 0 estimates) in 127.4 ms total (4.248 ms average).